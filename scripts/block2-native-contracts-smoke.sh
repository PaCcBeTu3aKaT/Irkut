#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
F=src/test/fixtures/block2/native-contracts
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    [[ "$(./irkut run "$F/default_borrow.irk" --output "$TMP/borrow-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == $'42\n42' ]]
    [[ "$(./irkut run "$F/default_explicit.irk" --output "$TMP/explicit-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == '42' ]]
    for test in default_close default_escape default_return; do
        case "$test" in default_close) code=0002;; default_escape) code=0003;; default_return) code=0001;; esac
        if ./irkut check "$F/$test.irk" "${flags[@]}" > "$TMP/error" 2>&1; then echo "FAIL accepted $test/$mode" >&2; exit 1; fi
        grep -q "ИРК-РЕГ-$code" "$TMP/error" || { cat "$TMP/error"; exit 1; }
    done
    printf 'OK: default argument region borrowing, named calls, explicit argument, close, escape and return (%s)\n' "$mode"
    [[ "$(./irkut run "$F/chain.irk" --output "$TMP/chain-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == $'42\nfalse\n42' ]]
    class=$(find "$TMP/chain-$mode" -name '\$IrkutEntry\$*.class' -print -quit)
    javap -p -c "$class" > "$TMP/bytecode"
    awk '/public static long цепь\(/ {f=1; next} f && /public static/ {exit} f {print}' "$TMP/bytecode" > "$TMP/chain.bytecode"
    awk '/public static boolean идентичность\(/ {f=1; next} f && /public static/ {exit} f {print}' "$TMP/bytecode" > "$TMP/identity.bytecode"
    if [[ "$mode" == opt ]]; then
        [[ $(grep -Ec 'invokestatic.*\$irk\$scalar\$.*:\(JZ\)J' "$TMP/chain.bytecode") == 2 ]]
        grep -Eq 'invokestatic.*\$irk\$scalar\$.*:\(JJ\)J' "$TMP/chain.bytecode"
        ! grep -Eq ':[[:space:]]+(new|invokevirtual|checkcast)[[:space:]]' "$TMP/chain.bytecode"
    else
        [[ $(grep -Ec 'invokestatic.*фабрика:' "$TMP/chain.bytecode") == 2 ]]
    fi
    grep -Eq 'invokestatic.*фабрика:' "$TMP/identity.bytecode"
    printf 'OK: primitive factory-to-consumer chains and preserved identity (%s)\n' "$mode"
done
javac --release 27 -encoding UTF-8 -cp dist/irkut-compiler.jar -d "$TMP/java" "$F/NativeBindingVerification.java"
java --enable-native-access=ALL-UNNAMED -Xverify:all -cp "$TMP/java:dist/irkut-compiler.jar" иркут.память.NativeBindingVerification
