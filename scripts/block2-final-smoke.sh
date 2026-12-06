#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
F=src/test/fixtures/block2/final
cc -std=c11 -O2 -shared -fPIC "$F/abi.c" -o "$TMP/native.so"
sed "s|__LIB__|$TMP/native.so|g" "$F/abi.irk" > "$TMP/abi.irk"
cat > "$TMP/pointer_escape.irk" <<IRK
подключить иркут.память.*
подключить java.lang.foreign.MemorySegment
@внешний(библиотека = "$TMP/native.so", заимствует = истина, результат_из = "b")
внешняя функция next_ptr(b: Буфер<целое32>): MemorySegment
функция утечка(): MemorySegment {
    использовать (а = Арена.локальная()) { вернуть next_ptr(а.выделить<целое32>(2)) }
}
IRK
cat > "$TMP/critical.irk" <<'IRK'
@внешний(библиотека = "m", символ = "sqrt")
внешняя функция корень(x: дробное64): дробное64
@внешний(библиотека = "m", символ = "sqrt", критический = ложь)
внешняя функция корень_обычный(x: дробное64): дробное64
вывести(корень(144.0))
вывести(корень_обычный(144.0))
IRK
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    [[ "$(./irkut run "$TMP/abi.irk" --output "$TMP/abi-$mode" --jvm-arg --enable-native-access=ALL-UNNAMED --jvm-arg -Xverify:all "${flags[@]}")" == $'16\n26\n54\n42\n14\n20\n30\n8\n42\n0\nbounds rejected' ]]
    printf 'OK: 11 aggregate and pointer ABI results (%s)\n' "$mode"
    [[ "$(./irkut run "$F/layout.irk" --output "$TMP/layout-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == $'SoA\n999\nAoS\n16000\nAoS' ]]
    printf 'OK: auto-layout selects SoA, AoS and native-compatible AoS (%s)\n' "$mode"
    [[ "$(./irkut run "$F/scalar.irk" --output "$TMP/scalar-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == $'42\n42\n42' ]]
    class=$(find "$TMP/scalar-$mode" -name '\$IrkutEntry\$*.class' -print -quit)
    javap -p -c -s "$class" > "$TMP/scalar.bytecode"
    if [[ "$mode" == opt ]]; then
        grep -Fq 'descriptor: (JZ)J' "$TMP/scalar.bytecode"
        grep -Fq 'descriptor: (JJZ)J' "$TMP/scalar.bytecode"
        grep -Eq 'invokestatic.*\$irk\$scalar\$.*:\(JZ\)J' "$TMP/scalar.bytecode"
        grep -Eq 'invokestatic.*\$irk\$scalar\$.*:\(JJZ\)J' "$TMP/scalar.bytecode"
        awk '/public static long прямой\(/ {f=1; next} f && /public static/ {exit} f {print}' "$TMP/scalar.bytecode" > "$TMP/projection.bytecode"
        grep -Eq 'invokestatic.*\$irk\$scalar\$' "$TMP/projection.bytecode"
        ! grep -Eq ':[[:space:]]+new[[:space:]]' "$TMP/projection.bytecode"
    else
        ! grep -Fq '$irk$scalar$' "$TMP/scalar.bytecode"
    fi
    printf 'OK: primitive return ABI and original Java ABI (%s)\n' "$mode"
    ./irkut build "$F/Lib.irk" --output "$TMP/lib-$mode" "${flags[@]}" >/dev/null
    [[ "$(./irkut run "$F/use.irk" --classpath "$TMP/lib-$mode" --output "$TMP/use-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == 42 ]]
    for test in close return escape; do
        case "$test" in close) code=0002;; return) code=0001;; escape) code=0003;; esac
        if ./irkut check "$F/$test.irk" --classpath "$TMP/lib-$mode" "${flags[@]}" > "$TMP/error" 2>&1; then echo "FAIL accepted $test/$mode" >&2; exit 1; fi
        grep -q "ИРК-РЕГ-$code" "$TMP/error" || { cat "$TMP/error"; exit 1; }
    done
    if ./irkut check "$TMP/pointer_escape.irk" "${flags[@]}" > "$TMP/error" 2>&1; then echo "FAIL accepted pointer escape/$mode" >&2; exit 1; fi
    grep -q 'ИРК-РЕГ-0001' "$TMP/error"
    printf 'OK: cross-module borrowing, close, escape, and pointer escape (%s)\n' "$mode"
    [[ "$(./irkut run "$TMP/critical.irk" --output "$TMP/critical-$mode" --jvm-arg --enable-native-access=ALL-UNNAMED --jvm-arg -Xverify:all "${flags[@]}")" == $'12.0\n12.0' ]]
    ./irkut check "$TMP/critical.irk" --dump-ir=mir "${flags[@]}" > "$TMP/critical.mir"
    grep -q 'symbol=sqrt, critical=true.*criticalSpecified=false' "$TMP/critical.mir"
    grep -q 'symbol=sqrt, critical=false.*criticalSpecified=true' "$TMP/critical.mir"
    printf 'OK: known-leaf critical inference and explicit override (%s)\n' "$mode"
done
