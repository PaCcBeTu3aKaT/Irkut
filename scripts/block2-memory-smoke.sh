#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
javac --release 27 -encoding UTF-8 -cp dist/irkut-compiler.jar -d "$TMP" src/test/java/irkut/Block2MemoryTest.java
java -Xverify:all -cp "dist/irkut-compiler.jar:$TMP" irkut.Block2MemoryTest
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    [[ "$(./irkut run examples/block2/memory.irk --jvm-arg -Xverify:all "${flags[@]}")" == $'4\n42' ]]
    [[ "$(./irkut run examples/block2/copy.irk --jvm-arg -Xverify:all "${flags[@]}")" == $'125\n16' ]]
    [[ "$(./irkut run examples/block2/cleanup.irk --jvm-arg -Xverify:all "${flags[@]}")" == $'false\nfalse' ]]
    [[ "$(./irkut run examples/block2/return.irk --jvm-arg -Xverify:all "${flags[@]}")" == $'7\nfalse\nfalse' ]]
    printf 'OK: memory, copy, exception, return (%s)\n' "$mode"
done
