#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/v1" "$TMP/v2"
printf 'package ext; public enum Mode { A,B,C }\n' > "$TMP/Mode.java"
javac -d "$TMP/v1" "$TMP/Mode.java"
printf 'package ext; public enum Mode { C,A,B,D }\n' > "$TMP/Mode.java"
javac -d "$TMP/v2" "$TMP/Mode.java"
cat > "$TMP/enum.irk" <<'IRK'
подключить ext.Mode
функция код(m: Mode): целое32 = выбор (m) {
    Mode.A -> 10
    Mode.B -> 20
    Mode.C -> 30
    иначе -> 99
}
вывести(код(Mode.A))
вывести(код(Mode.B))
вывести(код(Mode.C))
IRK
cat > "$TMP/flags.irk" <<'IRK'
функция диапазоны(флаг: логическое): целое32 {
    перем итог: целое32 = 0
    если флаг {
        пусть веткаА: целое32 = 10
        итог += веткаА
    } иначе {
        пусть веткаБ: целое32 = 20
        итог += веткаБ
    }
    вернуть итог
}
функция nullable(n: целое32): целое32 {
    перем х: целое32? = 100
    перем пара: целое32? = пусто
    если n > 0 { пара = n }
    вернуть (х ?? 0) + (пара ?? 5)
}
вывести(диапазоны(истина))
вывести(диапазоны(ложь))
вывести(nullable(7))
вывести(nullable(0))
вывести(целое32.класс.getName())
IRK
for mode in opt no-opt; do
 flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
 out="$TMP/out-$mode"
 "$ROOT/irkut" build "$TMP/enum.irk" --classpath "$TMP/v1" --output "$out" "${flags[@]}" >/dev/null
 entry=$(find "$out" -name '\$IrkutEntry\$*.class' -printf '%P\n' | sed 's/\.class$//;s#/#.#g')
 [[ -n "$entry" ]]
 [[ "$(java -Xverify:all -cp "$out:$TMP/v2" "$entry")" == $'10\n20\n30' ]]
 echo "OK external enum binary evolution/$mode"
 [[ "$("$ROOT/irkut" run "$TMP/flags.irk" --jvm-arg -Xverify:all "${flags[@]}")" == $'10\n20\n107\n105\nint' ]]
 echo "OK nullable and lexical branches/$mode"
 [[ "$("$ROOT/irkut" run "$TMP/enum.irk" --classpath "$TMP/v2" --feature no-switch-opt --output "$TMP/noswitch-$mode" --jvm-arg -Xverify:all "${flags[@]}")" == $'10\n20\n30' ]]
 find "$TMP/noswitch-$mode" -name '\$IrkutEntry\$*.class' -print0 | xargs -0 javap -c > "$TMP/no-switch.txt"
 if grep -Eq 'tableswitch|lookupswitch' "$TMP/no-switch.txt"; then exit 1; fi
 echo "OK no-switch-opt/$mode"
done
"$ROOT/irkut" build "$TMP/flags.irk" --feature no-mir-scalar-nullable --feature no-condy-constants --profile performance --output "$TMP/disabled" >/dev/null
find "$TMP/disabled" -name '\$IrkutEntry\$*.class' -print0 | xargs -0 javap -c -l -v > "$TMP/disabled.txt"
grep -q 'Integer.valueOf' "$TMP/disabled.txt"
if grep -q 'ConstantBootstraps.primitiveClass' "$TMP/disabled.txt"; then exit 1; fi
if grep -Eq '^[[:space:]]+[0-9]+[[:space:]]+[0-9]+[[:space:]]+[0-9]+[[:space:]]+(веткаА|веткаБ|итог|пара|флаг)[[:space:]]' "$TMP/disabled.txt"; then exit 1; fi
echo 'OK disabled nullable/condy/debug features'
for args in '--feature unknown' '--feature switch-opt --feature switch-opt' '--feature switch-opt --feature no-switch-opt' '--profile jvm --feature preview-gpu'; do
 # shellcheck disable=SC2086
 if "$ROOT/irkut" check "$TMP/flags.irk" $args > "$TMP/error" 2>&1; then echo "FAIL $args"; exit 1; fi
 grep -q 'ИРК-КОНФ-' "$TMP/error"
 echo "OK rejected $args"
done
# Invalid binary metadata must be diagnosed, not silently treated as Java.
mkdir -p "$TMP/meta"
cat > "$TMP/Broken.java" <<'JAVA'
package ext;
@иркут.рантайм.IrkutMetadata(schemaVersion=999)
public class Broken { public static int number() { return 42; } }
JAVA
cat > "$TMP/Invalid.java" <<'JAVA'
package ext;
@иркут.рантайм.IrkutMetadata(nullability="return=maybe")
public class Invalid { public static int number() { return 42; } }
JAVA
cat > "$TMP/Missing.java" <<'JAVA'
package ext;
public class Missing { public static int $irk$marker() { return 0; } public static int number() { return 42; } }
JAVA
javac -encoding UTF-8 -cp "$ROOT/dist/irkut-compiler.jar" -d "$TMP/meta" "$TMP/"{Broken,Invalid,Missing}.java
for spec in Broken:0001 Invalid:0002 Missing:0003; do
 name=${spec%:*}; code=${spec#*:}
 printf 'подключить ext.%s\nвывести(%s.number())\n' "$name" "$name" > "$TMP/meta.irk"
 if "$ROOT/irkut" check "$TMP/meta.irk" --classpath "$TMP/meta" --feature strict-metadata > "$TMP/error" 2>&1; then echo "FAIL metadata $name"; exit 1; fi
 grep -q "ИРК-МЕТА-$code" "$TMP/error"
 echo "OK rejected invalid metadata $name"
done
# Visibility of members in a separately compiled Irkut library.
mkdir -p "$TMP/internal-lib/src/main/irkut"
cat > "$TMP/internal-lib/irk.toml" <<'TOML'
[project]
name="InternalLib"
version="1.0.0"
kind="library"
[build]
target="jvm"
jvm_target=27
TOML
cat > "$TMP/internal-lib/src/main/irk/Lib.irk" <<'IRK'
модуль доступ
класс Данные {
    внутреннее свойство секрет: строка перем = "секрет"
    внутренний перем скрытое: целое32 = 8
    публичное свойство значение: целое32? перем = пусто
    внутренний функция скрытая(): целое32 = 42
    внутренний создать() {}
    создать(n: целое32) {}
}
IRK
"$ROOT/irkut" build --project "$TMP/internal-lib" --output "$TMP/internal.jar" >/dev/null
rm -rf "$TMP/internal-lib"
for kind in ctor field property method; do
 case $kind in
  ctor) statement='пусть d = новый Данные()';;
  field) statement='пусть d = новый Данные(1); вывести(d.скрытое)';;
  property) statement='пусть d = новый Данные(1); вывести(d.секрет)';;
  method) statement='пусть d = новый Данные(1); вывести(d.скрытая())';;
 esac
 printf 'подключить доступ.Данные\n%s\n' "$statement" > "$TMP/internal.irk"
 if "$ROOT/irkut" check "$TMP/internal.irk" --classpath "$TMP/internal.jar" > "$TMP/error" 2>&1; then echo "FAIL internal $kind"; exit 1; fi
 grep -q 'ИРК-ДОСТ-0002' "$TMP/error"
 echo "OK internal $kind"
done
cat > "$TMP/same.irk" <<'IRK'
модуль доступ
подключить доступ.Данные
пусть d = новый Данные()
вывести(d.скрытая())
вывести(d.секрет)
вывести(d.скрытое)
вывести(d.значение ?? 7)
IRK
[[ "$("$ROOT/irkut" run "$TMP/same.irk" --classpath "$TMP/internal.jar" --feature strict-metadata --jvm-arg -Xverify:all)" == $'42\nсекрет\n8\n7' ]]
echo 'OK same-module internal access and nullable property'
