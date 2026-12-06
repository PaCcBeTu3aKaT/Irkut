#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
if [[ $# != 1 && $# != 2 ]]; then
    echo "Usage: $0 <gdx.jar> [javafx-sdk/lib]" >&2
    exit 2
fi
GDX="$(realpath "$1")"
[[ -f "$GDX" ]] || { echo 'Missing libGDX jar' >&2; exit 2; }
tests=(gdx_math gdx_compound gdx_camera gdx_adapter gdx_input gdx_iterable gdx_objectmap)
FX=""
if [[ $# == 2 ]]; then
    FX="$(realpath "$2")"
    [[ -f "$FX/javafx.controls.jar" && -f "$FX/javafx.fxml.jar" ]] || { echo 'Missing JavaFX dependencies' >&2; exit 2; }
    tests+=(fx_property fx_app fx_fxml)
fi
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cp "$ROOT/src/test/integration/java-libraries/"* "$TMP/"
cd "$TMP"
mkdir -p "$TMP/java"
javac --release 27 -encoding UTF-8 -cp "$GDX" -d "$TMP/java" "$TMP/CompoundInput.java"
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    for test in "${tests[@]}"; do
        case "$test" in
            gdx_math) expected=$'5.0\n6.0\n10\ngdx\n1';;
            gdx_compound) expected=$'true\ntrue\ntrue\ntrue\ntrue\ntrue';;
            gdx_camera) expected='true';;
            gdx_adapter) expected=$'create\nrender\ndispose';;
            gdx_input) expected=$'29\ntrue';;
            gdx_iterable) expected='gdx';;
            gdx_objectmap) expected=$'40\n17\n42\ntest\n42\n19';;
            fx_property) expected=$'15\n25';;
            fx_app) expected=$'CLICK\ntrue';;
            fx_fxml) expected=$'true\nFXML_CLICK';;
        esac
        if [[ "$test" == gdx_compound ]]; then
            actual="$("$ROOT/irkut" run "$TMP/$test.irk" --classpath "$GDX:$TMP/java" --jvm-arg -Xverify:all "${flags[@]}")"
        elif [[ "$test" == gdx_* ]]; then
            actual="$("$ROOT/irkut" run "$TMP/$test.irk" --classpath "$GDX" --jvm-arg -Xverify:all "${flags[@]}")"
        else
            xvfb=(); if command -v xvfb-run >/dev/null 2>&1; then xvfb=(xvfb-run -a); fi
            actual="$("${xvfb[@]}" "$ROOT/irkut" run "$TMP/$test.irk" --module-path "$FX" --add-modules javafx.controls,javafx.fxml --jvm-arg -Xverify:all --jvm-arg --enable-native-access=javafx.graphics "${flags[@]}")"
        fi
        [[ "$actual" == "$expected" ]] || { printf 'FAIL %s/%s\n%s\n' "$test" "$mode" "$actual" >&2; exit 1; }
        printf 'OK %s/%s\n%s\n' "$test" "$mode" "$actual"
    done
done
