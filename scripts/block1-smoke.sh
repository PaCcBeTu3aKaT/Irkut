#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8
export LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

./scripts/build.sh

TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
fail() { echo "Ошибка проверки Блока 1: $*" >&2; exit 1; }

[ "$(./irkut --version)" = '2.0.0' ] || fail 'Ожидалась версия 2.0.0'

mkdir -p "$TMP/test-classes"
javac --release 27 -encoding UTF-8 -cp "$ROOT/dist/irkut-compiler.jar" -d "$TMP/test-classes" "$ROOT/src/test/java/irkut/Block1VerificationTest.java"
java -Xverify:all -cp "$ROOT/dist/irkut-compiler.jar:$TMP/test-classes" irkut.Block1VerificationTest

./irkut проверить examples/hello.irk --dump-ir=hir | grep -q "ИРК-IR: HIR" || fail '--dump-ir=hir'
./irkut проверить examples/hello.irk --dump-ir=mir | grep -q "ИРК-IR: MIR" || fail '--dump-ir=mir'
./irkut проверить examples/hello.irk --dump-ir=lir | grep -q "ИРК-IR: JVM-LIR" || fail '--dump-ir=lir'

cat > "$TMP/line_trace.irk" <<'IRK'
подключить иркут.ошибки.ОшибкаФормата
функция упасть() {
    выбросить новый ОшибкаФормата("тест строки")
}
упасть()
IRK
set +e
TRACE_OUT="$(./irkut запустить "$TMP/line_trace.irk" 2>&1)"
TRACE_RC=$?
set -e
[ "$TRACE_RC" -ne 0 ] || fail 'Ожидалось исключение'
echo "$TRACE_OUT" | grep -q "line_trace.irk:3" || fail "Неверный номер строки в стектрейсе: $TRACE_OUT"

mkdir -p "$TMP/no_clinit_src/ext" "$TMP/no_clinit_cls"
cat > "$TMP/no_clinit_src/ext/SideEffectLib.java" <<'JAVA'
package ext;
public final class SideEffectLib {
    static {
        if (true) throw new RuntimeException("CLINIT_EXECUTED_DURING_COMPILE");
    }
    public static int compute(int x) { return x + 1; }
}
JAVA
javac --release 27 -encoding UTF-8 -d "$TMP/no_clinit_cls" "$TMP/no_clinit_src/ext/SideEffectLib.java"
cat > "$TMP/check_no_clinit.irk" <<'IRK'
подключить ext.SideEffectLib
функция тест(а: целое32): целое32 = SideEffectLib.compute(а)
IRK
./irkut проверить "$TMP/check_no_clinit.irk" --classpath "$TMP/no_clinit_cls" >/dev/null || fail 'JavaInterop не должен исполнять <clinit> при компиляции'

# Regression: direct scalar LIR emission, return/assignment widening and verifier.
cat > "$TMP/scalar_lir.irk" <<'IRK'
функция add(a: целое32, b: целое32): целое32 { вернуть a + b }
функция wide(): целое64 { вернуть 42 }
функция assign(): целое64 { перем a: целое64 = 10; a = 42; вернуть a }
вывести(add(20, 22))
вывести(wide())
вывести(assign())
IRK
EXPECTED=$'42\n42\n42'
[ "$(./irkut запустить "$TMP/scalar_lir.irk" --jvm-arg -Xverify:all)" = "$EXPECTED" ] || fail 'Scalar JVM-LIR'
[ "$(./irkut запустить "$TMP/scalar_lir.irk" --no-opt --jvm-arg -Xverify:all)" = "$EXPECTED" ] || fail 'Scalar JVM-LIR parity'

# Regressions: separate bindings, phi edge liveness and class hierarchy resolution.
cat > "$TMP/shadow.irk" <<'IRK'
перем x: целое32 = 10
если истина {
    перем x: целое32 = 20
    x += 2
    вывести(x)
}
вывести(x)
если истина {
    перем x: дробное32 = 1.5f
    x += 2.0f
    вывести(x)
}
вывести(x)
IRK
EXPECTED=$'22\n10\n3.5\n10'
for mode in opt no-opt; do
    flags=()
    if [ "$mode" = no-opt ]; then flags+=(--no-opt); fi
    [ "$(./irkut запустить "$TMP/shadow.irk" "${flags[@]}" --jvm-arg -Xverify:all)" = "$EXPECTED" ] || fail "SSA lexical binding ($mode)"
    [ "$(./irkut запустить examples/nullable_battle.irk "${flags[@]}" --jvm-arg -Xverify:all)" = $'Без оружия\nКлинок Иркута\n39\n2\nс оружием' ] || fail "Nullable class resolution ($mode)"
done

# Regression: exception edges must observe committed assignments, not later writes.
cat > "$TMP/exception_commit.irk" <<'IRK'
подключить java.lang.IllegalArgumentException
перем x: целое32 = 1
перем y: целое64 = 10
попробовать {
    x = 7
    y = 70
    выбросить новый IllegalArgumentException("test")
} поймать (e: IllegalArgumentException) {
    вывести(x)
    вывести(y)
    x += 2
}
вывести(x)
вывести(y)
IRK
for mode in opt no-opt; do
    flags=()
    if [ "$mode" = no-opt ]; then flags+=(--no-opt); fi
    [ "$(./irkut запустить "$TMP/exception_commit.irk" "${flags[@]}" --jvm-arg -Xverify:all)" = $'7\n70\n9\n70' ] || fail "SSA exception edge ($mode)"
done

echo "Проверка Блока 1 (JDK 27, Class-File API, ИРК-IR) успешно пройдена."
