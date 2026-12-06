#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
F=src/test/fixtures/block2/acceptance
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    for test in ptr catchregion ring; do
        code=0001; [[ "$test" != catchregion ]] || code=0002
        if ./irkut check "$F/$test.irk" "${flags[@]}" >"$TMP/error" 2>&1; then echo "FAIL accepted $test/$mode" >&2; exit 1; fi
        grep -q "ИРК-РЕГ-$code" "$TMP/error" || { cat "$TMP/error"; exit 1; }
    done
    out="$TMP/layout-$mode"
    ./irkut build "$F/scalar_layout.irk" --output "$out" "${flags[@]}" >/dev/null
    javac --release 27 -encoding UTF-8 -cp "$out" -d "$out" "$F/ScalarLayoutVerification.java"
    java -Xverify:all -cp "$out" ScalarLayoutVerification
    printf 'OK: 3 region rejection cases (%s)\n' "$mode"
done
