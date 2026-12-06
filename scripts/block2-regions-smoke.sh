#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
F=src/test/fixtures/block2/regions
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    for test in return lambda callback_escape segment; do
        if ./irkut check "$F/$test.irk" "${flags[@]}" >"$TMP/log" 2>&1; then echo "FAIL accepted $test/$mode" >&2; exit 1; fi
        grep -q 'ИРК-РЕГ-0001' "$TMP/log" || { cat "$TMP/log"; exit 1; }
    done
    for test in closed branch closecall phi alias; do
        if ./irkut check "$F/$test.irk" "${flags[@]}" >"$TMP/log" 2>&1; then echo "FAIL accepted $test/$mode" >&2; exit 1; fi
        grep -q 'ИРК-РЕГ-0002' "$TMP/log" || { cat "$TMP/log"; exit 1; }
    done
    for test in field call array java; do
        if ./irkut check "$F/$test.irk" "${flags[@]}" >"$TMP/log" 2>&1; then echo "FAIL accepted $test/$mode" >&2; exit 1; fi
        grep -q 'ИРК-РЕГ-0003' "$TMP/log" || { cat "$TMP/log"; exit 1; }
    done
    if ./irkut check "$F/auto.irk" "${flags[@]}" >"$TMP/log" 2>&1; then echo "FAIL accepted auto/$mode" >&2; exit 1; fi
    grep -q 'ИРК-РЕГ-0004' "$TMP/log" || { cat "$TMP/log"; exit 1; }
    if ./irkut check "$F/loop_alias.irk" "${flags[@]}" >"$TMP/log" 2>&1; then echo "FAIL accepted loop_alias/$mode" >&2; exit 1; fi
    grep -Eq 'ИРК-РЕГ-000(2|5)' "$TMP/log" || { cat "$TMP/log"; exit 1; }
    for test in borrow locallambda named auto_valid loop; do
        expected=42; [[ "$test" != loop ]] || expected=6
        actual="$(./irkut run "$F/$test.irk" --jvm-arg -Xverify:all --output "$TMP/out" "${flags[@]}")"
        [[ "$actual" == "$expected" ]] || { printf 'FAIL %s/%s: %s\n' "$test" "$mode" "$actual"; exit 1; }
    done
    printf 'OK: 15 rejected and 5 accepted region programs (%s)\n' "$mode"
done
