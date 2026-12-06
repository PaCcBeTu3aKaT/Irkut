#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
F=src/test/fixtures/block2/constructors-nullable
reject() {
    local code=$1; shift
    if ./irkut check "$@" > "$TMP/error" 2>&1; then echo "FAIL accepted $*" >&2; exit 1; fi
    grep -q "ИРК-РЕГ-$code" "$TMP/error" || { cat "$TMP/error"; exit 1; }
}
for libmode in opt no-opt; do
    flags=(); [[ "$libmode" != no-opt ]] || flags+=(--no-opt)
    ./irkut build "$F/Lib.irk" --output "$TMP/lib-$libmode" "${flags[@]}" >/dev/null
    javap -p -v -classpath "$TMP/lib-$libmode" тест.Reader > "$TMP/reader-meta"
    [[ $(grep -c 'regions="v1:' "$TMP/reader-meta") -ge 2 ]]
    for mode in opt no-opt; do
        flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
        [[ "$(./irkut run "$F/use.irk" --classpath "$TMP/lib-$libmode" --output "$TMP/use-$libmode-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == $'43\n42' ]]
        reject 0002 "$F/close.irk" --classpath "$TMP/lib-$libmode" "${flags[@]}"
        reject 0003 "$F/escape.irk" --classpath "$TMP/lib-$libmode" "${flags[@]}"
        reject 0004 "$F/auto.irk" --classpath "$TMP/lib-$libmode" "${flags[@]}"
        printf 'OK: binary constructor contracts, named/default calls, close/escape/auto (%s/%s)\n' "$libmode" "$mode"
    done
done
expected=$'5\n0\n-1\n6\n0\n-1\nЖ\n0\n?\n7\n0\n-1\n8\n0\n-1\n2.5\n-0.0\n-1.0\n3.5\n-0.0\n-1.0\ntrue\nfalse\ntrue\n43\n42\nfalse\nfalse\n42\n-1\n-1\n3\nNaN'
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    [[ "$(./irkut run "$F/delegate.irk" --output "$TMP/delegate-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == $'42\n43' ]]
    reject 0002 "$F/delegate_close.irk" "${flags[@]}"
    reject 0003 "$F/delegate_escape.irk" "${flags[@]}"
    reject 0003 "$F/unknown_java.irk" "${flags[@]}"
    printf 'OK: local, delegated, inherited and unknown Java constructors (%s)\n' "$mode"
    [[ "$(./irkut run "$F/nullable.irk" --output "$TMP/nullable-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == "$expected" ]]
    class=$(find "$TMP/nullable-$mode" -name '\$IrkutEntry\$*.class' -print -quit)
    javap -p -c "$class" > "$TMP/bytecode"
    for fn in pairI8 pairI16 pairCh pairI32 pairI64 pairF32 pairF64 pairBool nonnull cycle identity generic; do
        awk -v n="$fn" '$0 ~ "public static .* " n "\\(" {f=1; next} f && /public static/ {exit} f {print}' "$TMP/bytecode" > "$TMP/method"
        test -s "$TMP/method"
        if [[ "$mode" == opt && "$fn" != identity && "$fn" != generic ]]; then
            ! grep -Eq ':[[:space:]]+new[[:space:]]|\.getV:|java/lang/(Byte|Short|Character|Integer|Long|Float|Double|Boolean)\.valueOf:' "$TMP/method" || { cat "$TMP/method"; exit 1; }
        else
            grep -Eq ':[[:space:]]+new[[:space:]]' "$TMP/method"
        fi
    done
    printf 'OK: all 8 nullable value carriers, real null/zero/NaN, loop, identity/generic fallback and bytecode (%s)\n' "$mode"
done
