#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
F=src/test/fixtures/block2/ffi
cc -std=c11 -O2 -shared -fPIC "$F/native.c" -o "$TMP/native.so"
sed "s|__LIB__|$TMP/native.so|g" "$F/native.irk" > "$TMP/native.irk"
expected=$'10.0\n42\n12\n2000\nЖ\n42\n2.5\n3.5\ntrue\n42\n42\n30\n42\n42\n42\n42\n42.0\ncallback\n42\n100\nSoA rejected\ncallback failure caught'
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    actual="$(./irkut run "$TMP/native.irk" --output "$TMP/$mode" --jvm-arg --enable-native-access=ALL-UNNAMED --jvm-arg -Xverify:all "${flags[@]}")"
    [[ "$actual" == "$expected" ]] || { printf 'FAIL native (%s):\n%s\n' "$mode" "$actual"; exit 1; }
    class="$(find "$TMP/$mode" -name '\$IrkutEntry\$*.class' -print -quit)"
    javap -p -v "$class" > "$TMP/javap"
    grep -q 'MethodHandle.invokeExact:(DDD)D' "$TMP/javap"
    grep -q 'MethodHandle.invokeExact:(\[II)I' "$TMP/javap"
    grep -q 'Dynamic.*\$irk\$native:Ljava/lang/invoke/MethodHandle;' "$TMP/javap"
    ./irkut check "$TMP/native.irk" --dump-ir=mir "${flags[@]}" > "$TMP/mir"
    grep -q 'NativeCallInstr' "$TMP/mir"
    printf 'OK: 22 native outputs, downcall/upcall, condy and invokeExact (%s)\n' "$mode"
done
reject() {
    local name="$1" code="$2"; shift 2
    printf '%s\n' "$@" >"$TMP/$name.irk"
    if ./irkut check "$TMP/$name.irk" >"$TMP/log" 2>&1; then echo "FAIL accepted $name" >&2; exit 1; fi
    grep -Eq "$code" "$TMP/log" || { cat "$TMP/log"; exit 1; }
}
reject unborrowed 'ИРК-FFI-0001' 'подключить иркут.память.*' '@внешний(библиотека = "c")' 'внешняя функция bad(b: Буфер<целое32>): целое32'
reject heap_noncritical 'ИРК-FFI-0001' '@внешний(библиотека = "c", заимствует = истина)' 'внешняя функция bad(b: целое32[]): целое32'
reject callback_critical 'ИРК-FFI-0001' 'подключить иркут.память.*' '@внешний(библиотека = "c", критический = истина, заимствует = истина)' 'внешняя функция bad(b: Колбэк): целое32'
reject unsupported 'ИРК-FFI-0001' '@внешний(библиотека = "c")' 'внешняя функция bad(b: строка): целое32'
reject pointer_result 'ИРК-FFI-0001' 'подключить java.lang.foreign.MemorySegment' '@внешний(библиотека = "c")' 'внешняя функция bad(): MemorySegment'
reject missing_annotation 'Внешняя функция требует' 'внешняя функция bad(x: целое32): целое32'
reject explicit_body 'Внешняя функция требует' '@внешний(библиотека = "c")' 'внешняя функция bad(x: целое32): целое32 = x'
reject default_arg 'Внешняя функция требует' '@внешний(библиотека = "c")' 'внешняя функция bad(x: целое32 = 1): целое32'
reject invalid_option 'Неизвестный параметр' '@внешний(библиотека = "c", ошибка = истина)' 'внешняя функция bad(x: целое32): целое32'
printf 'OK: 9 rejected native declarations\n'
