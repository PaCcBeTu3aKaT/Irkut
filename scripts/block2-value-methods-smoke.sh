#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
F=src/test/fixtures/block2/value-methods
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    [[ "$(./irkut run "$F/methods.irk" --output "$TMP/methods-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == $'52\n41\nделение' ]]
    class=$(find "$TMP/methods-$mode" -name '\$IrkutEntry\$*.class' -print -quit)
    javap -p -s -c "$class" > "$TMP/methods.bytecode"
    for name in расчёт цепочка; do
        awk -v name="$name" 'index($0,"public static long " name "(") {f=1; next} f && /public static/ {exit} f {print}' "$TMP/methods.bytecode" > "$TMP/method.bytecode"
        grep -q 'descriptor: (J)J' "$TMP/method.bytecode"
        if [[ "$mode" == opt ]]; then
            ! grep -Eq ':[[:space:]]+new[[:space:]]|:[[:space:]]+invokevirtual' "$TMP/method.bytecode"
        else
            grep -Eq ':[[:space:]]+new[[:space:]]' "$TMP/method.bytecode"
            grep -Eq ':[[:space:]]+invokevirtual' "$TMP/method.bytecode"
        fi
    done
    printf 'OK: value methods, chained calls, named arguments and division exception (%s)\n' "$mode"
    [[ "$(./irkut run "$F/phi_borrow.irk" --output "$TMP/phi-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == $'40\n42' ]]
    for test in phi_close phi_escape phi_return; do
        case "$test" in phi_close) code=0002;; phi_escape) code=0003;; phi_return) code=0001;; esac
        if ./irkut check "$F/$test.irk" "${flags[@]}" > "$TMP/error" 2>&1; then echo "FAIL accepted $test/$mode" >&2; exit 1; fi
        grep -q "ИРК-РЕГ-$code" "$TMP/error" || { cat "$TMP/error"; exit 1; }
    done
    printf 'OK: SSA lambda alternatives: borrowing, close, escape and return (%s)\n' "$mode"
done
