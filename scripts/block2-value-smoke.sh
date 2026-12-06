#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    [[ "$(./irkut run examples/block2/value.irk --jvm-arg -Xverify:all "${flags[@]}")" == $'42\n84\ntrue\nfalse\n7' ]]
    printf 'OK: value class semantics (%s)\n' "$mode"
done
cat > "$TMP/scalar.irk" <<'IRK'
значение класс Ид(пусть код: целое64)
функция scalar(x: целое64): целое64 {
    пусть a = новый Ид(x)
    вернуть a.код
}
вывести(scalar(42))
IRK
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    ./irkut build "$TMP/scalar.irk" --output "$TMP/$mode" "${flags[@]}" >/dev/null
    entry=$(find "$TMP/$mode/irkut" -name '*Entry*.class' -print -quit)
    javap -p -c "$entry" > "$TMP/$mode.bytecode"
    if [[ "$mode" == opt ]]; then
        ! grep -Eq '^[[:space:]]*[0-9]+:[[:space:]]+new[[:space:]]' "$TMP/$mode.bytecode"
    else
        grep -Eq '^[[:space:]]*[0-9]+:[[:space:]]+new[[:space:]]' "$TMP/$mode.bytecode"
    fi
    printf 'OK: allocation bytecode (%s)\n' "$mode"
done
cat > "$TMP/flow.irk" <<'IRK'
значение класс Ид(пусть код: целое64)
функция ветка(x: целое64, да: логическое): целое64 {
    пусть a = новый Ид(x)
    если да {
        вернуть a.код
    }
    вернуть a.код + 1
}
функция передать(x: Ид): целое64 = x.код
функция nullable(x: Ид?): целое64 {
    если x != пусто {
        вернуть x.код
    }
    вернуть -1
}
пусть значение = 17
вывести(значение)
вывести(ветка(42, истина))
вывести(ветка(42, ложь))
вывести(передать(новый Ид(7)))
вывести(nullable(новый Ид(9)))
вывести(nullable(пусто))
IRK
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    [[ "$(./irkut run "$TMP/flow.irk" --jvm-arg -Xverify:all "${flags[@]}")" == $'17\n42\n43\n7\n9\n-1' ]]
    printf 'OK: branches, argument escape, nullable and contextual keyword (%s)\n' "$mode"
done
cat > "$TMP/types.irk" <<'IRK'
модуль values
значение класс I8(пусть v: байт)
значение класс I16(пусть v: целое16)
значение класс Ch(пусть v: символ)
значение класс I32(пусть v: целое32)
значение класс I64(пусть v: целое64)
значение класс F32(пусть v: дробное32)
значение класс F64(пусть v: дробное64)
значение класс Bool(пусть v: логическое)
IRK
./irkut build "$TMP/types.irk" --output "$TMP/types" >/dev/null
cat > "$TMP/ValueCheck.java" <<'JAVA'
import values.*;
public class ValueCheck {
    static void same(Object a,Object b,Object c) {
        if(!a.equals(b)||!b.equals(a)||a.hashCode()!=b.hashCode()||a.equals(c)||a.equals(null)||a.equals("x")) throw new AssertionError(a.getClass());
    }
    public static void main(String[] args) {
        same(new I8((byte)1),new I8((byte)1),new I8((byte)2));
        same(new I16((short)1),new I16((short)1),new I16((short)2));
        same(new Ch('a'),new Ch('a'),new Ch('b'));
        same(new I32(1),new I32(1),new I32(2));
        same(new I64(1),new I64(1),new I64(2));
        same(new F32(Float.NaN),new F32(Float.NaN),new F32(0));
        same(new F64(Double.NaN),new F64(Double.NaN),new F64(0));
        same(new Bool(true),new Bool(true),new Bool(false));
        same(new F32(0f),new F32(0f),new F32(-0f));
        same(new F64(0d),new F64(0d),new F64(-0d));
        if(new I32(1).equals(new I64(1))||new I64(9).getV()!=9)throw new AssertionError();
        System.out.println("OK: Java equality/hash, eight primitive types and nominal type");
    }
}
JAVA
javac -encoding UTF-8 -cp "$TMP/types" -d "$TMP/types" "$TMP/ValueCheck.java"
java -Xverify:all -cp "$TMP/types" ValueCheck
for invalid in 'значение класс X(перем v: целое32)' 'значение класс X(пусть v: строка)' 'значение класс X(пусть v: целое32?)' 'значение класс X(пусть v: целое32, пусть w: целое32)' $'значение класс X(пусть v: целое32) {\nперем extra = 1\n}' $'значение класс X(пусть v: целое32)\nпусть x = новый X(1)\nx.v = 2' $'значение класс X(пусть v: целое32)\nзначение класс Y(пусть v: целое32)\nпусть x: X = новый Y(1)'; do
    printf '%s\n' "$invalid" > "$TMP/invalid.irk"
    if ./irkut check "$TMP/invalid.irk" > "$TMP/error" 2>&1; then
        printf 'FAIL: %s\n' "$invalid" >&2; exit 1
    fi
done
printf 'OK: 7 negative syntax/type checks\n'
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    [[ "$(./irkut run examples/block2/value_abi.irk --jvm-arg -Xverify:all "${flags[@]}")" == $'128\n5\n2\n42\n9' ]]
    ./irkut build examples/block2/value_abi.irk --output "$TMP/abi-$mode" "${flags[@]}" >/dev/null
    entry=$(find "$TMP/abi-$mode/irkut" -name '*Entry*.class' -print -quit)
    javap -p -c -s "$entry" > "$TMP/abi-$mode.bytecode"
    if [[ "$mode" == opt ]]; then
        grep -Fq 'descriptor: (JJJZ)J' "$TMP/abi-$mode.bytecode"
        grep -Eq 'invokestatic.*\$irk\$scalar\$' "$TMP/abi-$mode.bytecode"
        grep -Fq 'расчёт(' "$TMP/abi-$mode.bytecode"
    else
        ! grep -Fq '$irk$scalar$' "$TMP/abi-$mode.bytecode"
    fi
    printf 'OK: SSA phi, named arguments, value factories, primitive internal ABI (%s)\n' "$mode"
done
cat > "$TMP/loop.irk" <<'IRK'
значение класс Ид(пусть код: целое64) {
    свойство twice: целое64 пусть {
        получить { вернуть это.код * 2 }
    }
}
функция цикл(x: Ид, n: целое32): целое64 {
    перем a = x
    перем i = 0
    пока i < n {
        a = новый Ид(a.код + 1)
        i += 1
    }
    вернуть a.код
}
функция escape(x: Ид): Ид = x
функция mainCalc(n: целое32): целое64 = цикл(новый Ид(42), n)
вывести(mainCalc(20))
вывести(escape(новый Ид(17)).код)
вывести(новый Ид(10).twice)
IRK
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    [[ "$(./irkut run "$TMP/loop.irk" --jvm-arg -Xverify:all "${flags[@]}")" == $'62\n17\n20' ]]
    printf 'OK: loop-carried scalar phi, escaping value, computed property (%s)\n' "$mode"
done
