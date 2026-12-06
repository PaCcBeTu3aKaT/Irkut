#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
F="$ROOT/src/test/fixtures/interop/compound"
javac --release 27 -encoding UTF-8 -d "$TMP/java" "$F/Side.java"
EXPECTED=$'13\n2\n1\n9000000003\nold3\n4.5\n5.5\n1\n13\nold3\n13\nold3'
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    actual="$("$ROOT/irkut" run "$F/order.irk" --classpath "$TMP/java" --output "$TMP/out-$mode" --jvm-arg -Xverify:all "${flags[@]}")"
    [[ "$actual" == "$EXPECTED" ]] || { printf 'FAIL assignment-order/%s\n%s\n' "$mode" "$actual" >&2; exit 1; }
    printf 'OK: 12 assignment order/type results (%s)\n' "$mode"
done
