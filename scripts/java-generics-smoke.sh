#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/java"
cat > "$TMP/GenericProbe.java" <<'JAVA'
package probe;
import java.util.ArrayList;
import java.util.List;
public class GenericProbe<A,B> {
    public A key;
    public B value;
    public List<B> values = new ArrayList<>();
    public <A extends B> A same(A v) { return v; }
    public <X extends A> B lookup(X k) { return value; }
    public static <T extends Comparable<T>> T identity(T v) { return v; }
    public static class Child<X,Y> extends GenericProbe<Y,X> {}
}
JAVA
javac --release 27 -encoding UTF-8 -d "$TMP/java" "$TMP/GenericProbe.java"
cat > "$TMP/valid.irk" <<'IRK'
подключить probe.GenericProbe
пусть p = новый GenericProbe<строка, целое32>()
вывести(p.value ?? 17)
p.key = "key"
p.value = 42
пусть n: целое32? = p.value
вывести(n)
вывести(p.lookup("key"))
вывести(p.same(12))
вывести(GenericProbe.identity("abc"))
пусть c = новый GenericProbe.Child<целое32, строка>()
c.key = "child"
c.value = 99
вывести(c.lookup("child") ?? 0)
вывести(c.key ?? "missing")
c.values?.add(7)
вывести(c.values?.get(0) ?? 0)
пусть r: GenericProbe<строка, целое32>? = p
вывести(r?.value ?? 0)
пусть absent: GenericProbe<строка, целое32>? = пусто
вывести(absent?.value ?? 23)
p.value = пусто
вывести(p.value ?? 19)
IRK
cat > "$TMP/wrong-bound.irk" <<'IRK'
подключить probe.GenericProbe
пусть p = новый GenericProbe<строка, целое32>()
вывести(p.lookup(3))
IRK
cat > "$TMP/wrong-shadow.irk" <<'IRK'
подключить probe.GenericProbe
пусть p = новый GenericProbe<строка, целое32>()
вывести(p.same("bad"))
IRK
cat > "$TMP/wrong-field.irk" <<'IRK'
подключить probe.GenericProbe
пусть p = новый GenericProbe.Child<целое32, строка>()
p.value = "bad"
IRK
cat > "$TMP/wrong-box.irk" <<'IRK'
подключить probe.GenericProbe
пусть p = новый GenericProbe<строка, целое64>()
p.value = 42
IRK
cat > "$TMP/wrong-nullability.irk" <<'IRK'
подключить probe.GenericProbe
пусть p = новый GenericProbe<строка, целое32>()
пусть n: целое32 = p.value
IRK
cat > "$TMP/wrong-recursive-bound.irk" <<'IRK'
подключить probe.GenericProbe
подключить java.lang.Object
вывести(GenericProbe.identity(новый Object()))
IRK
cd "$TMP"
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    actual="$("$ROOT/irkut" run "$TMP/valid.irk" --classpath "$TMP/java" --jvm-arg -Xverify:all "${flags[@]}")"
    expected=$'17\n42\n42\n12\nabc\n99\nchild\n7\n42\n23\n19'
    [[ "$actual" == "$expected" ]] || { printf 'FAIL valid/%s\n%s\n' "$mode" "$actual" >&2; exit 1; }
    printf 'OK valid/%s\n%s\n' "$mode" "$actual"
    for test in wrong-bound wrong-shadow wrong-field wrong-box wrong-nullability wrong-recursive-bound; do
        if "$ROOT/irkut" check "$TMP/$test.irk" --classpath "$TMP/java" "${flags[@]}" > "$TMP/error.log" 2>&1; then
            printf 'FAIL %s/%s (accepted)\n' "$test" "$mode" >&2; exit 1
        fi
        if ! grep -Eq 'ИРК-(ОБОБ|ТИП|JVM)-' "$TMP/error.log"; then cat "$TMP/error.log" >&2; exit 1; fi
        printf 'OK %s/%s (отклонён)\n' "$test" "$mode"
    done
done
