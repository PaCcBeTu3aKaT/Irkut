#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
F=src/test/fixtures/block2/nullable-specialization
LIB="$F/Lib.irk"
expected=$'42\n-1\ntrue\nfalse\ntrue\ntrue\ntrue\n-2\n0\n-3\nfalse\ntrue\ntrue'
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    [[ "$(./irkut run "$F/nullable_params.irk" --output "$TMP/nullable-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == "$expected" ]]
    class=$(find "$TMP/nullable-$mode" -name '\$IrkutEntry\$*.class' -print -quit)
    javap -p -c "$class" > "$TMP/bytecode"
    for fn in вычислить сравнить имена сравнитьД одинаковый неизвестный; do
        awk -v n="$fn" '$0 ~ "public static .* " n "\\(" {f=1; next} f && /public static/ {exit} f {print}' "$TMP/bytecode" > "$TMP/method"
        test -s "$TMP/method"
        if [[ "$mode" == opt && "$fn" != одинаковый && "$fn" != неизвестный ]]; then
            grep -q '\$irk\$scalar\$nullable\$' "$TMP/method"
            ! grep -Eq ':[[:space:]]+new[[:space:]]' "$TMP/method" || { cat "$TMP/method"; exit 1; }
        else
            ! grep -q '\$irk\$scalar\$nullable\$' "$TMP/method"
        fi
    done
    if [[ "$mode" == opt ]]; then
        grep -q '(JZJ)J' "$TMP/bytecode"
        grep -q '(JZJZ)Z' "$TMP/bytecode"
        grep -q '(DZDZ)Z' "$TMP/bytecode"
    fi
    printf 'OK: nullable parameters, named arguments, null/zero/NaN, identity/unknown-object fallback and bytecode (%s)\n' "$mode"
    ./irkut build "$LIB" --output "$TMP/lib-$mode" "${flags[@]}" >/dev/null
    javap -p -v -classpath "$TMP/lib-$mode" тест.MaskApi > "$TMP/meta"
    grep -q 'regionMasks="p1:0=v1::::00;p1:1=v1::0::00;' "$TMP/meta"
    javap -p -v -classpath "$TMP/lib-$mode" тест.WideApi > "$TMP/wide-meta"
    grep -q 'regionMasks="p31:0=v1::::00;p31:1=v1::0::00;p32:0=' "$TMP/wide-meta"
    for app in opt no-opt; do
        appflags=(); [[ "$app" != no-opt ]] || appflags+=(--no-opt)
        [[ "$(./irkut run "$F/masks_safe.irk" --classpath "$TMP/lib-$mode" --output "$TMP/masks-$mode-$app" --jvm-arg -Xverify:all "${appflags[@]}")" == $'1\n6\n10\n42\n42\n42' ]]
        for test in masks_escape wide_escape wide_ctor; do
            code=0003
            if ./irkut check "$F/$test.irk" --classpath "$TMP/lib-$mode" "${appflags[@]}" > "$TMP/error" 2>&1; then echo "FAIL accepted unsafe projected mask: $test"; exit 1; fi
            grep -q "ИРК-РЕГ-$code" "$TMP/error" || { cat "$TMP/error"; exit 1; }
        done
        printf 'OK: large mask projections, safe/unsafe defaults (%s/%s)\n' "$mode" "$app"
    done
done
mkdir -p "$TMP/project/src/main/irk"
cp "$LIB" "$TMP/project/src/main/irk/Lib.irk"
cat > "$TMP/project/irk.toml" <<'TOML'
[project]
name = "Masks14"
version = "1.0.0"
kind = "application"
[build]
target = "jvm"
jvm_target = 27
entry = "src/main/irk/main.irk"
TOML
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    cp "$F/masks_safe.irk" "$TMP/project/src/main/irk/main.irk"
    [[ "$(./irkut run --project "$TMP/project" --output "$TMP/project-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == $'1\n6\n10\n42\n42\n42' ]]
    for test in masks_escape wide_escape wide_ctor; do
        cp "$F/$test.irk" "$TMP/project/src/main/irk/main.irk"
        code=0003
        if ./irkut check --project "$TMP/project" "${flags[@]}" > "$TMP/error" 2>&1; then echo "FAIL accepted unsafe projected mask: $test"; exit 1; fi
        grep -q "ИРК-РЕГ-$code" "$TMP/error" || { cat "$TMP/error"; exit 1; }
    done
    printf 'OK: local large mask projection (%s)\n' "$mode"
done
