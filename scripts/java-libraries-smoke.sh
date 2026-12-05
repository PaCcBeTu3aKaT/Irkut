#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
if [[ $# != 2 ]]; then
    echo "Usage: $0 <gdx.jar> <javafx-sdk/lib>" >&2
    exit 2
fi
GDX="$(realpath "$1")"
FX="$(realpath "$2")"
[[ -f "$GDX" && -f "$FX/javafx.controls.jar" && -f "$FX/javafx.fxml.jar" ]] || { echo 'Missing Java library dependencies' >&2; exit 2; }
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cp "$ROOT/src/test/integration/java-libraries/"* "$TMP/"
cd "$TMP"
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    for test in gdx_math gdx_adapter gdx_input gdx_iterable gdx_objectmap fx_property fx_app fx_fxml; do
        case "$test" in
            gdx_math) expected=$'5.0\n6.0\n10\ngdx\n1';;
            gdx_adapter) expected=$'create\nrender\ndispose';;
            gdx_input) expected=$'29\ntrue';;
            gdx_iterable) expected='gdx';;
            gdx_objectmap) expected=$'40\n17\n42\ntest\n42\n19';;
            fx_property) expected=$'15\n25';;
            fx_app) expected=$'CLICK\ntrue';;
            fx_fxml) expected=$'true\nFXML_CLICK';;
        esac
        if [[ "$test" == gdx_* ]]; then
            actual="$("$ROOT/irkut" run "$TMP/$test.irk" --classpath "$GDX" --jvm-arg -Xverify:all "${flags[@]}")"
        else
            xvfb=(); if command -v xvfb-run >/dev/null 2>&1; then xvfb=(xvfb-run -a); fi
            actual="$("${xvfb[@]}" "$ROOT/irkut" run "$TMP/$test.irk" --module-path "$FX" --add-modules javafx.controls,javafx.fxml --jvm-arg -Xverify:all --jvm-arg --enable-native-access=javafx.graphics "${flags[@]}")"
        fi
        [[ "$actual" == "$expected" ]] || { printf 'FAIL %s/%s\n%s\n' "$test" "$mode" "$actual" >&2; exit 1; }
        printf 'OK %s/%s\n%s\n' "$test" "$mode" "$actual"
    done
done
