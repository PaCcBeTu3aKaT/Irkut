#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
fail() { echo "Ошибка проверки составного присваивания: $*" >&2; exit 1; }
mkdir -p "$TMP/java"
cat > "$TMP/Fields.java" <<'JAVA'
package probe;
public class Fields {
    public float f = 2.5f;
    public double d = 3.5;
    public int i = 10;
    public long l = 9000000000L;
    public byte b = 127;
    public short s = 32767;
    public char c = 65535;
    public boolean flag = true;
    public String text = "v";
    public final int fixed = 1;
    public static float sf = 1.5f;
    public static long sl = 7L;
    public static int receivers = 0;
    public static int calls = 0;
    public static final Fields shared = new Fields();
    public static Fields get() { receivers++; return shared; }
    public static int change() { calls++; shared.i = 100; return 3; }
    public static int changeStatic() { calls++; sl = 100; return 4; }
    public static class Child extends Fields {}
}
JAVA
javac --release 27 -encoding UTF-8 -d "$TMP/java" "$TMP/Fields.java"
cat > "$TMP/fields.irk" <<'IRK'
подключить probe.Fields
класс Игрок {
    свойство x: дробное32 перем = 2.0f
    свойство y: дробное32 перем = 3.0f
}
пусть a = новый Fields()
a.f += 1.0f
a.f -= 1
a.f *= 2
a.f /= 2.0f
вывести(a.f)
a.d += 1.25f
вывести(a.d)
a.i += 3
a.i *= 2
a.i -= 1
вывести(a.i)
a.l += 2
вывести(a.l)
a.b += 1
a.s += 1
a.c += 1
вывести(целое32(a.b))
вывести(целое32(a.s))
вывести(целое32(a.c))
a.i <<= 1
a.i >>= 2
a.i |= 8
a.i &= 31
a.i ^= 2
a.i >>>= 1
вывести(a.i)
a.flag &= ложь
a.flag |= истина
a.flag ^= истина
вывести(a.flag)
a.text += 12
вывести(a.text)
Fields.sf += 2
вывести(Fields.sf)
Fields.sl += Fields.changeStatic()
вывести(Fields.sl)
проверить_не_пусто(Fields.get()).i += Fields.change()
вывести(Fields.receivers)
вывести(Fields.calls)
вывести(проверить_не_пусто(Fields.shared).i)
пусть child = новый Fields.Child()
child.f += 2
вывести(child.f)
пусть игрок = новый Игрок()
игрок.x += 3
игрок.y -= 1.5f
вывести(игрок.x)
вывести(игрок.y)
IRK
expected=$'2.5\n4.75\n25\n9000000002\n-128\n-32768\n0\n7\nfalse\nv12\n3.5\n11\n1\n2\n13\n4.5\n5.0\n1.5'
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    actual="$("$ROOT/irkut" run "$TMP/fields.irk" --classpath "$TMP/java" --jvm-arg -Xverify:all "${flags[@]}")"
    [[ "$actual" == "$expected" ]] || fail "fields/$mode: $actual"
    echo "OK fields/$mode"
    for test in final type boolean integerDivision; do
        case "$test" in
            final) assignment='a.fixed += 1'; code='ИРК-ДОСТ-0001';;
            type) assignment='a.i += "нет"'; code='ИРК-ТИП-0601';;
            boolean) assignment='a.flag += истина'; code='ИРК-ТИП-0601';;
            integerDivision) assignment='a.i /= 2'; code='ИРК-ТИП-0601';;
        esac
        printf 'подключить probe.Fields\nпусть a = новый Fields()\n%s\n' "$assignment" > "$TMP/bad.irk"
        if "$ROOT/irkut" check "$TMP/bad.irk" --classpath "$TMP/java" "${flags[@]}" > "$TMP/bad.log" 2>&1; then fail "$test/$mode принят"; fi
        grep -q "$code" "$TMP/bad.log" || fail "$test/$mode: $(cat "$TMP/bad.log")"
        echo "OK $test/$mode (отклонён)"
    done
done
