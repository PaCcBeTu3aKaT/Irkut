#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8
export LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
rm -rf "$ROOT/build/compiler"
mkdir -p "$ROOT/build/compiler" "$ROOT/dist"
mapfile -d "" -t sources < <(find "$ROOT/src/main/java" -name '*.java' -print0 | LC_ALL=C sort -z)
javac --release 27 -encoding UTF-8 -d "$ROOT/build/compiler" "${sources[@]}"
printf 'Main-Class: irkut.cli.Main
Implementation-Title: Irkut
Implementation-Version: 2.1.0
' > "$ROOT/build/manifest.mf"
jar --create --file "$ROOT/dist/irkut-compiler.jar" --manifest "$ROOT/build/manifest.mf" --date=2026-11-19T00:00:00Z -C "$ROOT/build/compiler" .
printf 'Компилятор Иркута 2.1.0 (JDK 27) собран.
'
