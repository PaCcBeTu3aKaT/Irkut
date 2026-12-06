#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
cat > "$TMP/types.irk" <<'IRK'
модуль dense
подключить иркут.память.раскладка
структура Point {
    x: целое32
    y: целое32
}
@раскладка(SoA)
структура Mixed {
    tag: байт
    value: дробное64
    point: Point
    code: целое16
}
структура All {
    a: байт
    b: целое16
    c: символ
    d: целое32
    e: целое64
    f: дробное32
    g: дробное64
    h: логическое
}
IRK
./irkut build "$TMP/types.irk" --output "$TMP/types" >/dev/null
javac --release 27 -encoding UTF-8 -cp "dist/irkut-compiler.jar:$TMP/types" -d "$TMP/tests" src/test/fixtures/block2/Block2ContainersTest.java
java -Xverify:all -Xbatch -cp "dist/irkut-compiler.jar:$TMP/types:$TMP/tests" irkut.Block2ContainersTest
expected=$'SoA\n9\n42\n40\n9\n3\nAoS\n48\n99\n4\n1002\n2000\ntrue\n3000'
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    actual="$(./irkut run examples/block2/layouts.irk --jvm-arg -Xverify:all "${flags[@]}")"
    [[ "$actual" == "$expected" ]] || { printf 'unexpected layouts (%s):\n%s\n' "$mode" "$actual"; exit 1; }
    [[ "$(./irkut run examples/block2/pool.irk --jvm-arg -Xverify:all "${flags[@]}")" == $'true\n7\n2' ]]
    printf 'OK: layouts and pools (%s)\n' "$mode"
done
cat > "$TMP/iteration.irk" <<'IRK'
подключить иркут.память.*
структура Point { x: целое32; y: целое32 }
функция сумма(б: Буфер<Point>): целое32 {
    перем total = 0
    для p в б { total += p.x + p.y }
    вернуть total
}
функция числа(б: Буфер<целое32>): целое32 {
    перем total = 0
    для x в б { total += x }
    вернуть total
}
использовать (a = Арена.локальная()) {
    пусть p = a.выделить<Point>(2, раскладка = SoA)
    p[0].x = 15
    p[1].y = 27
    вывести(сумма(p))
    пусть n = a.выделить<целое32>(2)
    n[0] = 20
    n[1] = 22
    вывести(числа(n))
}
IRK
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    [[ "$(./irkut run "$TMP/iteration.irk" --jvm-arg -Xverify:all "${flags[@]}")" == $'42\n42' ]]
    ./irkut build "$TMP/iteration.irk" --output "$TMP/iteration-$mode" --dump-ir=mir "${flags[@]}" > "$TMP/iteration-$mode.mir"
    for fn in сумма числа; do
        sed -n "/^fn $fn(/,/^}/p" "$TMP/iteration-$mode.mir" > "$TMP/$fn.mir"
        grep -q 'foreach.memory.hdr' "$TMP/$fn.mir"
        grep -q 'targetName=получить_целое32' "$TMP/$fn.mir"
        ! grep -Eq 'java/util/Iterator|targetName=получить,|NewObjectInstr' "$TMP/$fn.mir"
    done
    printf 'OK: indexed primitive and field-only structure loops (%s)\n' "$mode"
done
