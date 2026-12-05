#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/lib/src/main/irkut" "$TMP/client"
cat > "$TMP/lib/irk.toml" <<'TOML'
[project]
name = "BinaryLib"
version = "1.0.0"
kind = "library"
[build]
target = "jvm"
jvm_target = 27
TOML
cat > "$TMP/lib/src/main/irk/Library.irk" <<'IRK'
модуль проверка
класс Коробка {
    свойство число: целое32 перем = 0
    свойство метка: строка пусть = "OK"
    создать(n: целое32 = 40) { число = n }
    функция сложить(a: целое32 = 1, b: целое32 = 2): целое32 = число + a + b
    функция пустое(): строка? = пусто
    функция числопустое(): целое32? = пусто
    функция строго(s: строка): строка = s
    внутренний функция скрытыйМетод(): целое32 = 99
}
внутренний класс Тайна {}
IRK
"$ROOT/irkut" build --project "$TMP/lib" --output "$TMP/lib.jar"
rm -rf "$TMP/lib"
cat > "$TMP/client/main.irk" <<'IRK'
подключить проверка.Коробка
пусть к = новый Коробка()
вывести(к.число)
вывести(к.метка)
вывести(к.сложить())
вывести(к.сложить(b = 4))
вывести(к.сложить(b = 3, a = 4))
к.число += 2
вывести(к.число)
вывести(к.пустое() ?? "null")
вывести(к.числопустое() ?? 42)
вывести(к.строго("test"))
пусть отсутствует: Коробка? = пусто
вывести(отсутствует?.число ?? 7)
IRK
cat > "$TMP/client/bad-null.irk" <<'IRK'
подключить проверка.Коробка
пусть к = новый Коробка()
к.строго(пусто)
IRK
cat > "$TMP/client/bad-val.irk" <<'IRK'
подключить проверка.Коробка
пусть к = новый Коробка()
к.метка = "BAD"
IRK
cat > "$TMP/client/bad-internal.irk" <<'IRK'
подключить проверка.Тайна
пусть t = новый Тайна()
IRK
cat > "$TMP/client/bad-name.irk" <<'IRK'
подключить проверка.Коробка
пусть к = новый Коробка()
к.сложить(несуществующий = 1)
IRK
cat > "$TMP/client/bad-internal-member.irk" <<'IRK'
подключить проверка.Коробка
пусть к = новый Коробка()
вывести(к.скрытыйМетод())
IRK
cat > "$TMP/client/switch.irk" <<'IRK'
подключить java.time.DayOfWeek
перечисление Цвет { Красный, Зелёный, Синий }
функция код(s: строка): целое32 = выбор (s) {
    "FB" -> 1
    "Ea" -> 2
    "hello" -> 3
    иначе -> 0
}
функция цвет(c: Цвет): целое32 = выбор (c) {
    Цвет.Красный -> 10
    Цвет.Зелёный -> 20
    Цвет.Синий -> 30
}
функция деньНедели(d: DayOfWeek): целое32 = выбор (d) {
    DayOfWeek.SATURDAY, DayOfWeek.SUNDAY -> 100
    DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY -> 200
}
вывести(код("FB"))
вывести(код("Ea"))
вывести(код("hello"))
вывести(код("other"))
вывести(цвет(Цвет.Зелёный))
вывести(деньНедели(DayOfWeek.FRIDAY))
IRK
cat > "$TMP/client/classliteral.irk" <<'IRK'
подключить java.lang.Integer
вывести(целое32.класс.getName())
вывести(Integer.class.getName())
IRK
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    actual=$("$ROOT/irkut" run "$TMP/client/main.irk" --classpath "$TMP/lib.jar" --jvm-arg -Xverify:all "${flags[@]}")
    [[ "$actual" == $'40\nOK\n43\n45\n47\n42\nnull\n42\ntest\n7' ]] || { echo "$actual"; exit 1; }
    echo "OK binary metadata/$mode"
    for test in bad-null bad-val bad-internal bad-internal-member bad-name; do
        if "$ROOT/irkut" check "$TMP/client/$test.irk" --classpath "$TMP/lib.jar" "${flags[@]}" >"$TMP/error.log" 2>&1; then echo "FAIL $test/$mode"; exit 1; fi
        grep -q 'ИРК-' "$TMP/error.log"; echo "OK $test/$mode (rejected)"
    done
    actual=$("$ROOT/irkut" run "$TMP/client/switch.irk" --profile performance --feature strict-metadata --feature switch-opt --jvm-arg -Xverify:all "${flags[@]}")
    [[ "$actual" == $'1\n2\n3\n0\n20\n200' ]] || { echo "$actual"; exit 1; }
    echo "OK string collision / enum switch/$mode"
    "$ROOT/irkut" build "$TMP/client/switch.irk" --output "$TMP/classes-$mode" "${flags[@]}" >/dev/null
    # Inspect class-file instructions, not merely the output of the program.
    find "$TMP/classes-$mode" -name '*.class' -print0 | xargs -0 javap -c > "$TMP/javap-$mode.log"
    grep -q lookupswitch "$TMP/javap-$mode.log"
    grep -q tableswitch "$TMP/javap-$mode.log"
    echo "OK actual JVM switch opcodes/$mode"
    actual=$("$ROOT/irkut" run "$TMP/client/classliteral.irk" --output "$TMP/condy-$mode" --jvm-arg -Xverify:all "${flags[@]}")
    [[ "$actual" == $'int\njava.lang.Integer' ]] || { echo "$actual"; exit 1; }
    find "$TMP/condy-$mode" -name '*.class' -print0 | xargs -0 javap -v > "$TMP/condy-$mode.log"
    grep -q 'Dynamic .*I:Ljava/lang/Class;' "$TMP/condy-$mode.log"
    grep -q 'ConstantBootstraps.primitiveClass' "$TMP/condy-$mode.log"
    echo "OK primitive ConstantDynamic and wrapper class/$mode"
done
