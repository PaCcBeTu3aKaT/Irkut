#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
F=src/test/fixtures/block2/scalar-lambdas
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    [[ "$(./irkut run "$F/scalar.irk" --output "$TMP/scalar-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == $'true\ntrue\nfalse\ntrue\n42\n43\nfalse\n42' ]]
    class=$(find "$TMP/scalar-$mode" -name '\$IrkutEntry\$*.class' -print -quit)
    javap -p -s -c "$class" > "$TMP/scalar.bytecode"
    if [[ "$mode" == opt ]]; then
        grep -Fq 'descriptor: (JJ)Z' "$TMP/scalar.bytecode"
        grep -Fq 'descriptor: (DD)Z' "$TMP/scalar.bytecode"
        grep -Fq 'descriptor: (JLjava/lang/String;)J' "$TMP/scalar.bytecode"
        grep -Fq 'java/lang/Double.compare:(DD)I' "$TMP/scalar.bytecode"
        awk '/public static long цепочка\(/ {f=1; next} f && /public static/ {exit} f {print}' "$TMP/scalar.bytecode" > "$TMP/alias.bytecode"
        grep -Eq 'invokestatic.*\$irk\$scalar\$.*:\(JZ\)J' "$TMP/alias.bytecode"
        ! grep -Eq ':[[:space:]]+new[[:space:]]' "$TMP/alias.bytecode"
        grep -Eq ':[[:space:]]+new[[:space:]]' "$TMP/scalar.bytecode"
    else
        ! grep -Fq '$irk$scalar$' "$TMP/scalar.bytecode"
    fi
    printf 'OK: nominal equality, signed zero, NaN, mixed parameters, aliases and identity (%s)\n' "$mode"
    [[ "$(./irkut run "$F/lambda_borrow.irk" --output "$TMP/lambda-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == $'40\n42' ]]
    [[ "$(./irkut run "$F/lambda_detached.irk" --output "$TMP/detached-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == 'да' ]]
    for test in lambda_close lambda_escape lambda_return lambda_auto_close; do
        case "$test" in lambda_close) code=0002;; lambda_escape) code=0003;; lambda_return) code=0001;; lambda_auto_close) code=0004;; esac
        if ./irkut check "$F/$test.irk" "${flags[@]}" > "$TMP/error" 2>&1; then echo "FAIL accepted $test/$mode" >&2; exit 1; fi
        grep -q "ИРК-РЕГ-$code" "$TMP/error" || { cat "$TMP/error"; exit 1; }
    done
    printf 'OK: direct lambda borrowing, escape, return and close contracts (%s)\n' "$mode"
done
