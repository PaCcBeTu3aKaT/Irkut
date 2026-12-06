#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
F=src/test/fixtures/block2/binary-regions
for libmode in opt no-opt; do
    flags=(); [[ "$libmode" != no-opt ]] || flags+=(--no-opt)
    ./irkut build "$F/Lib.irk" --output "$TMP/lib-$libmode" "${flags[@]}" >/dev/null
    javap -p -v -classpath "$TMP/lib-$libmode" тест.Lib > "$TMP/lib-$libmode.meta"
    grep -q 'regions="v1:' "$TMP/lib-$libmode.meta"
    for mode in opt no-opt; do
        flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
        [[ "$(./irkut run "$F/use.irk" --classpath "$TMP/lib-$libmode" --output "$TMP/use-$libmode-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == $'42\n43\n42\n8\n44' ]]
        for test in close escape return virtual; do
            case "$test" in close) code=0002;; escape|virtual) code=0003;; return) code=0001;; esac
            if ./irkut check "$F/$test.irk" --classpath "$TMP/lib-$libmode" "${flags[@]}" > "$TMP/error" 2>&1; then echo "FAIL accepted $test/$libmode/$mode" >&2; exit 1; fi
            grep -q "ИРК-РЕГ-$code" "$TMP/error" || { cat "$TMP/error"; exit 1; }
        done
        printf 'OK: separately compiled default and named calls, borrow/close/escape/return (%s/%s)\n' "$libmode" "$mode"
    done
done
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    [[ "$(./irkut run "$F/joins.irk" --output "$TMP/joins-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == $'41\n43\n41\n43\nfalse\ntrue' ]]
    class=$(find "$TMP/joins-$mode" -name '\$IrkutEntry\$*.class' -print -quit)
    javap -p -c "$class" > "$TMP/bytecode"
    awk '/public static long объединение\(/ {f=1; next} f && /public static/ {exit} f {print}' "$TMP/bytecode" > "$TMP/join.bytecode"
    awk '/public static long смешанное\(/ {f=1; next} f && /public static/ {exit} f {print}' "$TMP/bytecode" > "$TMP/mixed.bytecode"
    awk '/public static boolean идентичность\(/ {f=1; next} f && /public static/ {exit} f {print}' "$TMP/bytecode" > "$TMP/identity.bytecode"
    if [[ "$mode" == opt ]]; then
        [[ $(grep -Ec 'invokestatic.*\$irk\$scalar\$.*:\(JZ\)J' "$TMP/join.bytecode") == 2 ]]
        [[ $(grep -Ec 'invokestatic.*\$irk\$scalar\$.*:\(JZ\)J' "$TMP/mixed.bytecode") == 1 ]]
        ! grep -Eq ':[[:space:]]+(new|invokevirtual|checkcast)[[:space:]]' "$TMP/join.bytecode" "$TMP/mixed.bytecode"
    else
        [[ $(grep -Ec 'invokestatic.*фабрика:' "$TMP/join.bytecode") == 2 ]]
    fi
    grep -Eq 'invokestatic.*фабрика:' "$TMP/identity.bytecode"
    printf 'OK: scalar factory phi, mixed allocation phi and identity fallback (%s)\n' "$mode"
    [[ "$(./irkut run "$F/fallback.irk" --output "$TMP/fallback-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == $'42\n-1\n43' ]]
    printf 'OK: nullable and generic object fallback (%s)\n' "$mode"
done
