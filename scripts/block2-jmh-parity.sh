#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    out="$TMP/$mode"
    ./irkut build benchmarks/jmh/kernels.irk --output "$out" "${flags[@]}" >/dev/null
    entry="$(find "$out" -name '\$IrkutEntry\$*.class' -print -quit)"
    class="${entry#"$out/"}"
    printf '%s' "${class%.class}" | tr / . > "$out/irkut-entry.txt"
    javac --release 27 -encoding UTF-8 -cp "$out" -d "$out" benchmarks/jmh/src/main/java/irkutbench/jmh/KernelSupport.java
    java -Xverify:all -cp "$out" irkutbench.jmh.KernelSupport
    printf 'OK: kernel parity (%s)\n' "$mode"
done
