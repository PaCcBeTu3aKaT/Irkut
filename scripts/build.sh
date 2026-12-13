#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
exec java -Dfile.encoding=UTF-8 "$ROOT/scripts/Build.java" "$ROOT"
