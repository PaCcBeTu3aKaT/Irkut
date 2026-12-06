#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
F=src/test/fixtures/block2/default-masks
reject() {
    local code=$1; shift
    if ./irkut check "$@" > "$TMP/error" 2>&1; then echo "FAIL accepted $*" >&2; exit 1; fi
    grep -q "ИРК-РЕГ-$code" "$TMP/error" || { cat "$TMP/error"; exit 1; }
}
expected=$'42\n42\n42\n42\n42'
for libmode in opt no-opt; do
    flags=(); [[ "$libmode" != no-opt ]] || flags+=(--no-opt)
    ./irkut build "$F/Lib.irk" --output "$TMP/lib-$libmode" "${flags[@]}" >/dev/null
    javap -p -v -classpath "$TMP/lib-$libmode" тест.MaskApi > "$TMP/meta"
    grep -q 'regionMasks="2=v1::0::00;4=v1::::00;6=v1::0::00"' "$TMP/meta"
    grep -q 'regionMasks="-2147483648,0=v1::0::00;0,1=v1::::00;-2147483648,1=v1::0::00"' "$TMP/meta"
    javap -p -v -classpath "$TMP/lib-$libmode" тест.MaskReader > "$TMP/meta"
    grep -q 'regionMasks="2=v1::1::00;4=v1::::00;6=v1::1::00"' "$TMP/meta"
    for mode in opt no-opt; do
        flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
        [[ "$(./irkut run "$F/use.irk" --classpath "$TMP/lib-$libmode" --output "$TMP/use-$libmode-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == "$expected" ]]
        for test in escape ctor_escape multimask_escape; do reject 0003 "$F/$test.irk" --classpath "$TMP/lib-$libmode" "${flags[@]}"; done
        reject 0001 "$F/return.irk" --classpath "$TMP/lib-$libmode" "${flags[@]}"
        printf 'OK: separate masks, constructor, provenance, sign bit and second mask (%s/%s)\n' "$libmode" "$mode"
    done
done
mkdir -p "$TMP/project/src/main/irk"
cp "$F/Lib.irk" "$TMP/project/src/main/irk/Lib.irk"
cat > "$TMP/project/irk.toml" <<'TOML'
[project]
name = "Masks"
version = "1.0.0"
kind = "application"
[build]
target = "jvm"
jvm_target = 27
entry = "src/main/irk/main.irk"
TOML
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    cp "$F/use.irk" "$TMP/project/src/main/irk/main.irk"
    [[ "$(./irkut run --project "$TMP/project" --output "$TMP/project-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == "$expected" ]]
    for test in escape ctor_escape multimask_escape return; do
        cp "$F/$test.irk" "$TMP/project/src/main/irk/main.irk"
        code=0003; [[ "$test" != return ]] || code=0001
        reject "$code" --project "$TMP/project" "${flags[@]}"
    done
    printf 'OK: local mask contracts (%s)\n' "$mode"
    result=$'true\nfalse\nfalse\ntrue\nfalse\ntrue\nfalse\nfalse\ntrue\ntrue\nfalse\ntrue\nfalse\ntrue'
    [[ "$(./irkut run "$F/nullable_equal.irk" --output "$TMP/eq-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == "$result" ]]
    class=$(find "$TMP/eq-$mode" -name '\$IrkutEntry\$*.class' -print -quit)
    javap -p -c "$class" > "$TMP/bytecode"
    for fn in eqI neF eqB identity; do
        awk -v n="$fn" '$0 ~ "public static .* " n "\\(" {f=1; next} f && /public static/ {exit} f {print}' "$TMP/bytecode" > "$TMP/method"
        test -s "$TMP/method"
        if [[ "$mode" == opt && "$fn" != identity ]]; then
            ! grep -Eq ':[[:space:]]+new[[:space:]]|java/util/Objects.equals:' "$TMP/method" || { cat "$TMP/method"; exit 1; }
            if [[ "$fn" == neF ]]; then grep -q 'java/lang/Double.compare:' "$TMP/method"; fi
        else
            grep -Eq ':[[:space:]]+new[[:space:]]' "$TMP/method"
        fi
    done
    printf 'OK: nullable structural equality, null/zero/NaN, identity fallback and bytecode (%s)\n' "$mode"
done
