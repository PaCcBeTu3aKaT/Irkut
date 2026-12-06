#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
F=src/test/fixtures/block2/std430
cc -shared -fPIC "$F/read_flag.c" -o "$TMP/libflag.so"
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    out="$TMP/types-$mode"
    ./irkut build "$F/types.irk" --output "$out" "${flags[@]}" >/dev/null
    javac --release 27 -encoding UTF-8 -cp "$out" -d "$out" "$F/Std430Verification.java"
    java --enable-native-access=ALL-UNNAMED -Xverify:all -cp "$out" Std430Verification "$TMP/libflag.so"
    actual="$(./irkut run "$F/usage.irk" --jvm-arg -Xverify:all "${flags[@]}")"
    [[ "$actual" = $'true\n4\n48\ntrue\n42\n32\nfalse\n4\n24' ]] || { printf '%s\n' "$actual"; exit 1; }
    for test in escape copy_escape; do
        if ./irkut check "$F/$test.irk" "${flags[@]}" >"$TMP/error" 2>&1; then echo "FAIL accepted $test/$mode" >&2; exit 1; fi
        grep -q 'ИРК-РЕГ-0001' "$TMP/error" || { cat "$TMP/error"; exit 1; }
    done
    printf 'OK: std430 Irkut access, conversion, region checks (%s)\n' "$mode"
done
