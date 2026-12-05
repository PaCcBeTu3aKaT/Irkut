#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
fail() { echo "Ошибка проверки Java Interop: $*" >&2; exit 1; }
mkdir -p "$TMP/java"
cat > "$TMP/Contracts.java" <<'JAVA'
package probe;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
public class Contracts {
    public interface Parent<T> { T get(); void put(T t); }
    public interface Child<U> extends Parent<U> {}
    public static abstract class Base<T> { public abstract T value(); }
    public static class Texts extends ArrayList<String> { public Texts() { add("fixed"); } }
    public static abstract class Covariant { public abstract Object value(); }
    public interface Nested<T> { void take(List<T> values); }
    public static String run(Child<String> c) { c.put("java"); return c.get(); }
    public static String base(Base<String> c) { return c.value(); }
    public static int number(Supplier<Integer> s) { return s.get(); }
    public static Object covariant(Covariant c) { return c.value(); }
}
JAVA
javac --release 27 -encoding UTF-8 -d "$TMP/java" "$TMP/Contracts.java"
cat > "$TMP/bridges.irk" <<'IRK'
подключить java.util.function.Consumer
подключить java.util.function.Supplier
подключить probe.Contracts
класс Приёмник реализует Consumer<строка> {
    переопределить функция accept(s: строка): ничего { вывести(s) }
}
класс Источник реализует Supplier<строка> {
    переопределить функция get(): строка = "bridge"
}
класс C реализует Contracts.Child<строка> {
    переопределить функция get(): строка = "child"
    переопределить функция put(s: строка): ничего { вывести(s) }
}
класс B наследует Contracts.Base<строка> {
    переопределить функция value(): строка = "base"
}
класс Число реализует Supplier<целое32> {
    переопределить функция get(): целое32 = 42
}
класс Ковариант наследует Contracts.Covariant {
    переопределить функция value(): строка = "covariant"
}
пусть c: Consumer<строка> = новый Приёмник()
c.accept("interface")
пусть s: Supplier<строка> = новый Источник()
вывести(s.get())
вывести(Contracts.run(новый C()))
вывести(Contracts.base(новый B()))
вывести(Contracts.number(новый Число()))
вывести(Contracts.covariant(новый Ковариант()))
IRK
cat > "$TMP/iterable.irk" <<'IRK'
подключить java.util.ArrayList
подключить java.util.LinkedHashSet
подключить java.util.List
подключить probe.Contracts
пусть a = новый ArrayList<целое32>()
a.add(2)
a.add(3)
перем sum = 0
для x в a { sum += x }
вывести(sum)
пусть b = новый LinkedHashSet<строка>()
b.add("A")
b.add("B")
для x в b { вывести(x) }
пусть c = новый Contracts.Texts()
для x в c { вывести(x) }
пусть d: List<целое32> = a
для x в d { вывести(x) }
IRK
cat > "$TMP/wrong-bridge.irk" <<'IRK'
подключить java.util.function.Consumer
класс Ошибочный реализует Consumer<строка> {
    переопределить функция accept(s: целое32): ничего {}
}
IRK
cat > "$TMP/wrong-assignment.irk" <<'IRK'
подключить java.util.function.Consumer
класс Приёмник реализует Consumer<строка> {
    переопределить функция accept(s: строка): ничего {}
}
пусть c: Consumer<целое32> = новый Приёмник()
IRK
cat > "$TMP/wrong-nested.irk" <<'IRK'
подключить probe.Contracts
подключить java.util.List
класс Ошибочный реализует Contracts.Nested<строка> {
    переопределить функция take(values: List<целое32>): ничего {}
}
IRK
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    actual="$("$ROOT/irkut" run "$TMP/bridges.irk" --classpath "$TMP/java" --jvm-arg -Xverify:all "${flags[@]}")"
    [[ "$actual" == $'interface\nbridge\njava\nchild\nbase\n42\ncovariant' ]] || fail "bridge/$mode: $actual"
    echo "OK bridges/$mode"
    actual="$("$ROOT/irkut" run "$TMP/iterable.irk" --classpath "$TMP/java" --jvm-arg -Xverify:all "${flags[@]}")"
    [[ "$actual" == $'5\nA\nB\nfixed\n2\n3' ]] || fail "iterable/$mode: $actual"
    echo "OK iterable/$mode"
    for test in wrong-bridge wrong-assignment wrong-nested; do
        if "$ROOT/irkut" check "$TMP/$test.irk" --classpath "$TMP/java" "${flags[@]}" > "$TMP/$test.log" 2>&1; then
            fail "Несовместимый тип принят: $test/$mode"
        fi
        grep -Eq 'ИРК-(ООП|ОБОБ)-' "$TMP/$test.log" || fail "Неожиданная диагностика $test/$mode: $(cat "$TMP/$test.log")"
        echo "OK $test/$mode (отклонён)"
    done
done
