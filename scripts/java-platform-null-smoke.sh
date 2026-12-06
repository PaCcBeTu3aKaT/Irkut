#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
mkdir -p "$TMP/java" "$TMP/org/jspecify/annotations"
for annotation in Nullable NonNull; do
    printf 'package org.jspecify.annotations; import java.lang.annotation.*; @Target(ElementType.TYPE_USE) @Retention(RetentionPolicy.CLASS) public @interface %s {}\n' "$annotation" > "$TMP/org/jspecify/annotations/$annotation.java"
done
cat > "$TMP/Values.java" <<'JAVA'
package probe;
import org.jspecify.annotations.Nullable;
import org.jspecify.annotations.NonNull;
public class Values {
 public Values() {}
 public Values(@NonNull String text) { if(text == null) throw new AssertionError("unchecked"); }
 public static @Nullable String nullable() { return null; }
 public static @NonNull String nonnull() { return "certain"; }
 public static String accept(@NonNull String text) { if(text == null) throw new AssertionError("unchecked"); return text; }

 public static String value = "ok";
 public static String missing = null;
 public static int calls;
 public static String get() { calls++; return value; }
 public static String absent() { calls++; return null; }
 public static String[] array() { return new String[]{"a",null}; }
 public static String[] noArray() { return null; }
}
JAVA
javac --release 27 -encoding UTF-8 -d "$TMP/java" "$TMP/Values.java" "$TMP"/org/jspecify/annotations/*.java
cat > "$TMP/valid.irk" <<'IRK'
подключить probe.Values
подключить иркут.ошибки.ОшибкаПустогоЗначения
класс Обёртка {
    свойство поле: строка перем = Values.value
    функция принять(x: строка): строка = x
    функция изменить(): ничего { поле = Values.get() }
}
функция принять(s: строка): строка = s
функция аргумент(s: строка = Values.get()): строка = s
функция возврат(): строка { вернуть Values.absent() }
функция кратко(): строка = Values.absent()
пусть a: строка = Values.get()
вывести(a)
перем b: строка = "x"
b = Values.get()
вывести(b)
пусть w = новый Обёртка()
w.поле = Values.get()
w.изменить()
вывести(w.поле)
вывести(w.принять(Values.get()))
вывести(принять(Values.get()))
вывести(аргумент())
пусть opt: строка? = Values.missing
вывести(opt == пусто)
пусть inferred = Values.missing
вывести(inferred == пусто)
вывести(проверить_не_пусто(Values.value))
вывести(Values.array().length)
пусть el: строка = Values.array()[0]
вывести(el)
попробовать { вывести(возврат()) } поймать (e: ОшибкаПустогоЗначения) { вывести("return") }
попробовать { вывести(кратко()) } поймать (e: ОшибкаПустогоЗначения) { вывести("expr") }
попробовать { пусть bad: строка = Values.absent() } поймать (e: ОшибкаПустогоЗначения) { вывести("init") }
попробовать { b = Values.absent() } поймать (e: ОшибкаПустогоЗначения) { вывести("assign") }
попробовать { w.поле = Values.absent() } поймать (e: ОшибкаПустогоЗначения) { вывести("field") }
попробовать { вывести(принять(Values.absent())) } поймать (e: ОшибкаПустогоЗначения) { вывести("arg") }
попробовать { пусть bad: строка = Values.array()[1] } поймать (e: ОшибкаПустогоЗначения) { вывести("element") }
попробовать { вывести(Values.noArray().length) } поймать (e: ОшибкаПустогоЗначения) { вывести("array") }
вывести(Values.calls)
вывести(Values.accept(Values.value))
пусть j = новый Values(Values.value)
вывести(Values.nonnull())
пусть explicit: строка? = Values.nullable()
вывести(explicit == пусто)
попробовать { вывести(Values.accept(Values.missing)) } поймать (e: ОшибкаПустогоЗначения) { вывести("annotated argument") }
попробовать { пусть j2 = новый Values(Values.missing) } поймать (e: ОшибкаПустогоЗначения) { вывести("annotated constructor") }
IRK
expected=$'ok\nok\nok\nok\nok\nok\ntrue\ntrue\nok\n2\na\nreturn\nexpr\ninit\nassign\nfield\narg\nelement\narray\n13\nok\ncertain\ntrue\nannotated argument\nannotated constructor'
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    actual="$("$ROOT/irkut" run "$TMP/valid.irk" --classpath "$TMP/java" --jvm-arg -Xverify:all "${flags[@]}")"
    [[ "$actual" == "$expected" ]] || { printf 'FAIL platform/%s\n%s\n' "$mode" "$actual"; exit 1; }
    printf 'OK platform/%s: 25 results\n' "$mode"
    for test in declared return annotated argument literal constructor; do
        case "$test" in
            declared) code='пусть a: строка? = пусто
пусть b: строка = a';;
            return) code='функция f(): строка { пусть a: строка? = пусто
вернуть a }';;
            annotated) code='пусть a: строка = Values.nullable()';;
            argument) code='пусть a: строка? = пусто
вывести(Values.accept(a))';;
            literal) code='вывести(Values.accept(пусто))';;
            constructor) code='пусть a: строка? = пусто
пусть b = новый Values(a)';;
        esac
        printf 'подключить probe.Values\n%s\n' "$code" > "$TMP/bad.irk"
        if "$ROOT/irkut" check "$TMP/bad.irk" --classpath "$TMP/java" "${flags[@]}" > "$TMP/bad.log" 2>&1; then
            printf 'FAIL %s/%s accepted\n' "$test" "$mode"; exit 1
        fi
        grep -Eq 'ИРК-(NULL|ТИП|ФУН|JVM)-' "$TMP/bad.log" || { cat "$TMP/bad.log"; exit 1; }
        printf 'OK %s/%s rejected\n' "$test" "$mode"
    done
done
