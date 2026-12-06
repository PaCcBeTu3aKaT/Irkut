#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    ./irkut build benchmarks/value_return.irk --output "$TMP/$mode" "${flags[@]}" >/dev/null
    javac --release 27 -encoding UTF-8 -cp "$TMP/$mode" -d "$TMP/$mode" benchmarks/ValueReturnBench.java
    entry="$(find "$TMP/$mode/irkutbench" -name '\$IrkutEntry\$*.class' -print -quit)"
    class="irkutbench.$(basename "$entry" .class)"
    for fork in 1 2 3; do
        printf '%s fork %s: ' "$mode" "$fork"
        java -cp "$TMP/$mode" ValueReturnBench "$class"
    done
done
