#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
F=src/test/fixtures/block2/gpu-layout
cc -std=c11 "$F/host.c" -o "$TMP/host"
cc -std=c11 -shared -fPIC "$F/host.c" -o "$TMP/libhost.so"
"$TMP/host" | sort > "$TMP/host-layout.txt"
sed "s|__LIB__|$TMP/libhost.so|g" "$F/ffi.irk" > "$TMP/ffi.irk"
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    out="$TMP/types-$mode"
    ./irkut build "$F/types.irk" --output "$out" "${flags[@]}" >/dev/null
    javac --release 27 -encoding UTF-8 -cp "$out" -d "$out" "$F/LayoutVerification.java"
    java -Xverify:all -cp "$out" LayoutVerification | tee "$TMP/layout-$mode.txt"
    grep '^C-' "$TMP/layout-$mode.txt" | sort | diff -u "$TMP/host-layout.txt" -
    native="$(./irkut run "$TMP/ffi.irk" --jvm-arg --enable-native-access=ALL-UNNAMED --jvm-arg -Xverify:all "${flags[@]}")"
    [[ "$native" = $'6.0\n4.0\n3.0' ]] || { printf '%s\n' "$native"; exit 1; }
    echo "OK: 25 C sizeof/alignof/offsetof checks and vector/matrix FFI ($mode)"
    actual="$(./irkut run "$F/usage.irk" --classpath "$out" --jvm-arg -Xverify:all "${flags[@]}")"
    [[ "$actual" = $'2.0\n1.0\n3.0\n5.0\n0.0\n3.0\n1.0\n8.0\n3.0\n8.0\n3.0\n8.0\ntrue\n3.0\n32\n3.0' ]] || { printf '%s\n' "$actual"; exit 1; }
    for test in invalid invalid_class escape null_method null_constructor; do
        if ./irkut check "$F/$test.irk" "${flags[@]}" >"$TMP/error" 2>&1; then echo "FAIL accepted $test/$mode" >&2; exit 1; fi
        case "$test" in
            invalid*) code='ИРК-ПАМ-0003';;
            escape) code='ИРК-РЕГ-0001';;
            null_*) code='ИРК-NULL-0003';;
        esac
        grep -q "$code" "$TMP/error" || { cat "$TMP/error"; exit 1; }
    done
    if [[ "${1:-}" == --spirv ]]; then python3 scripts/block2-gpu-layout-shader.py "$TMP/layout-$mode.txt"; fi
    printf 'OK: GPU types, binary module, lifetime (%s)\n' "$mode"
done
