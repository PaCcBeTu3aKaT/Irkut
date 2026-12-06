#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
F=src/test/fixtures/block2/async
cc -std=c11 -O2 -shared -fPIC -pthread "$F/native.c" -o "$TMP/native.so"
sed "s|__LIB__|$TMP/native.so|g" "$F/native.irk" > "$TMP/native.irk"
expected=$'registration required\ntrue\nduplicate registration rejected\n40\n42\nfalse\nasync failure caught\n0'
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    actual="$(./irkut run "$TMP/native.irk" --output "$TMP/$mode" --jvm-arg --enable-native-access=ALL-UNNAMED --jvm-arg -Xverify:all "${flags[@]}")"
    [[ "$actual" == "$expected" ]] || { printf 'FAIL async (%s):\n%s\n' "$mode" "$actual"; exit 1; }
    printf 'OK: native pthread callbacks (%s)\n' "$mode"
    cat > "$TMP/capture.irk" <<'IRK'
подключить иркут.память.*
использовать (а = Арена.локальная()) {
    пусть б = а.выделить<целое32>(1)
    пусть cb = Нативные.асинхронный_колбэк_целое32(x -> б[0] + x)
}
IRK
    if ./irkut check "$TMP/capture.irk" "${flags[@]}" > "$TMP/log" 2>&1; then echo 'FAIL accepted regional capture'; exit 1; fi
    grep -q 'ИРК-РЕГ-0003' "$TMP/log" || { cat "$TMP/log"; exit 1; }
    printf 'OK: rejected regional capture (%s)\n' "$mode"
done
cat > "$TMP/critical.irk" <<'IRK'
подключить иркут.память.*
@внешний(библиотека = "c", критический = истина)
внешняя функция bad(cb: АсинхронныйКолбэк): ничего
IRK
if ./irkut check "$TMP/critical.irk" > "$TMP/log" 2>&1; then echo 'FAIL accepted critical callback'; exit 1; fi
grep -q 'ИРК-FFI-0001' "$TMP/log"
printf 'OK: rejected critical async callback\n'
javac -encoding UTF-8 -cp dist/irkut-compiler.jar -d "$TMP/java" "$F/AsyncVerification.java"
java --enable-native-access=ALL-UNNAMED -Xverify:all -cp "$TMP/java:dist/irkut-compiler.jar" иркут.память.AsyncVerification "$TMP/native.so"
