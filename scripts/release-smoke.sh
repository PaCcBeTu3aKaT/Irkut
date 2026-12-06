#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8
export LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
if [ ! -f dist/irkut-compiler.jar ]; then ./scripts/build.sh; fi
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
fail() { echo "Ошибка релизной проверки: $*" >&2; exit 1; }
[ "$(./irkut --version)" = '2.1.0' ] || fail 'Неверная версия CLI'
[ "$(./irkut запустить examples/hello.irk)" = $'Привет, Иркут!\nТекущая версия: 2.1.0' ] || fail 'Пример hello.irk'
[ "$(./irkut запустить examples/arithmetic.irk)" = $'75\n-3\n2\n2.5' ] || fail 'Арифметика'
[ "$(./irkut запустить examples/advanced_functions.irk)" = $'16\n8\n21' ] || fail 'Функции'
[ "$(./irkut запустить examples/syntax_variants.irk)" = $'16\n27\n10\n6\n4\n12\n12\n22\n32' ] || fail 'Альтернативные формы функций, методов и лямбд'
# Numeric names: new types are canonical; removed aliases must be rejected.
printf 'пусть х: целое32 = 5\nвывести(х)\n' > "$TMP/numeric_new.irk"
[ "$(./irkut запустить "$TMP/numeric_new.irk")" = '5' ] || fail 'Разрядное имя целое32'
printf 'пусть х: целое = 5\nвывести(х)\n' > "$TMP/numeric_old.irk"
if ./irkut проверить "$TMP/numeric_old.irk" >/dev/null 2>&1; then fail 'Старое имя целое не должно приниматься'; fi
[ "$(./irkut запустить examples/for_range_demo.irk | head -n 1)" = '15' ] || fail 'Диапазоны'
# Typed array iteration and primitive setters must match the generic (--no-opt) path.
cat > "$TMP/array_primitive.irk" <<'IRK'
подключить иркут.коллекции.*
пусть а: Массив<целое32> = [2, 3, 5, 7]
перем сумма: целое32 = 0
для х в а { если х == 3 { продолжить } сумма += х }
вывести(сумма)
пусть д: Массив<дробное32> = [дробное32(1.25), дробное32(2.25)]
перем р: дробное32 = дробное32(0.0)
для х в д { р += х }
вывести(р)
д.установить(1, дробное32(4.5))
вывести(д.получить(1))
IRK
EXPECTED=$'14\n3.5\n4.5'
[ "$(./irkut запустить "$TMP/array_primitive.irk")" = "$EXPECTED" ] || fail 'Typed array fast path'
[ "$(./irkut запустить "$TMP/array_primitive.irk" --no-opt)" = "$EXPECTED" ] || fail 'Typed array parity'
# Explicit primitive reads must use a direct JVM getter, with the erased
# generic path remaining equivalent when optimizations are disabled.
cat > "$TMP/array_read.irk" <<'IRK'
подключить иркут.коллекции.Массив
пусть а: Массив<целое32> = [10, 20, 30]
вывести(а.получить(1))
пусть б: Массив<дробное32> = [дробное32(1.5), дробное32(2.75)]
вывести(б.получить(1))
пусть в: Массив<целое64> = [целое64(10000000000)]
вывести(в.получить(0))
пусть г: Массив<логическое> = [истина, ложь]
вывести(г.получить(0))
пусть д: Массив<дробное64> = [дробное64(1.25), дробное64(2.5)]
вывести(д.получить(1))
IRK
EXPECTED=$'20\n2.75\n10000000000\ntrue\n2.5'
[ "$(./irkut запустить "$TMP/array_read.irk")" = "$EXPECTED" ] || fail 'Primitive array indexed reads'
[ "$(./irkut запустить "$TMP/array_read.irk" --no-opt)" = "$EXPECTED" ] || fail 'Primitive array read parity'
# Deep structural array operations must preserve equality/hash behavior for
# NaNs, signed zeroes, boxed vs primitive storage, nested arrays and cycles.
cat > "$TMP/ArraySemantics.java" <<'JAVA'
import иркут.коллекции.Массив;
public class ArraySemantics {
    public static void main(String[] args) {
        Массив<Object> a=new Массив<>(2,1),b=new Массив<>(2,1),c=new Массив<>(2);
        a.установить_целое32(0,1000);a.установить_целое32(1,2000);
        b.установить_целое32(0,1000);b.установить_целое32(1,2000);
        c.установить(0,Integer.valueOf(1000));c.установить(1,Integer.valueOf(2000));
        if(!a.equals(b)||!a.equals(c)||a.hashCode()!=b.hashCode()||a.hashCode()!=c.hashCode())throw new AssertionError("int/object parity");
        if(!a.toString().equals("[1000, 2000]"))throw new AssertionError("string");
        Массив<Object> nanA=new Массив<>(2,5),nanB=new Массив<>(2,5);
        nanA.установить_дробное32(0,Float.NaN);nanB.установить_дробное32(0,Float.NaN);
        nanA.установить_дробное32(1,-0.0f);nanB.установить_дробное32(1,+0.0f);
        if(nanA.equals(nanB))throw new AssertionError("signed zero");
        nanB.установить_дробное32(1,-0.0f);
        if(!nanA.equals(nanB)||nanA.hashCode()!=nanB.hashCode())throw new AssertionError("NaN");
        Массив<Object> nestedA=new Массив<>(1),nestedB=new Массив<>(1);
        nestedA.установить(0,a);nestedB.установить(0,b);
        if(!nestedA.equals(nestedB)||nestedA.hashCode()!=nestedB.hashCode())throw new AssertionError("nested");
        Массив<Object> cycle=new Массив<>(1);cycle.установить(0,cycle);
        if(!cycle.equals(cycle))throw new AssertionError("cycle");
        cycle.hashCode();
        System.out.println("OK");
    }
}
JAVA
javac --release 27 -encoding UTF-8 -cp "$ROOT/dist/irkut-compiler.jar" -d "$TMP" "$TMP/ArraySemantics.java"
[ "$(java -Xverify:all -cp "$ROOT/dist/irkut-compiler.jar:$TMP" ArraySemantics)" = 'OK' ] || fail 'Primitive array structural semantics'

# SSA join and loop-phi plus cross-method folding/inlining (compare with --no-opt).
cat > "$TMP/ssa_interproc.irk" <<'IRK'
функция чистая(а: целое32, б: целое32): целое32 = а * 3 + б
функция эффект(х: целое32): целое32 { вывести("арг"); вернуть х }
перем х: целое32 = 1
если х == 2 { х = 7 } иначе { х = 9 }
перем i: целое32 = 0
перем результат: целое64 = 0
пока i < 3 { результат += целое64(чистая(i, 2)); i += 1 }
вывести(х)
вывести(результат)
вывести(чистая(эффект(4), эффект(5)))
IRK
EXPECTED=$'9
15
арг
арг
17'
[ "$(./irkut запустить "$TMP/ssa_interproc.irk")" = "$EXPECTED" ] || fail 'SSA and interprocedural optimization'
[ "$(./irkut запустить "$TMP/ssa_interproc.irk" --no-opt)" = "$EXPECTED" ] || fail 'SSA and interprocedural parity'

./irkut создать "$TMP/Пример" > /dev/null
[ "$(./irkut запустить --project "$TMP/Пример")" = 'Иркут' ] || fail 'Создание и запуск проекта'
grep -q 'version = "1.0.0"' "$TMP/Пример/irk.toml" || fail 'Версия проекта'
./irkut проверить --project "$TMP/Пример" --diagnostics json > "$TMP/result.json"
grep -q '"compiler_version":"2.1.0"' "$TMP/result.json" || fail 'Версия JSON'
grep -q '"success":true' "$TMP/result.json" || fail 'JSON диагностика'
printf '%s\n' 'вывести(НеизвестноеИмя)' > "$TMP/ошибка.irk"
if ./irkut проверить "$TMP/ошибка.irk" --diagnostics json > "$TMP/invalid.json"; then fail 'Ошибочная программа прошла проверку'; fi
grep -q '"success":false' "$TMP/invalid.json" || fail 'Диагностика ошибки'
./irkut очистить "$TMP/Пример" > /dev/null
[ ! -d "$TMP/Пример/build" ] || fail 'Очистка проекта'
# Independent JVM interop without requiring Gradle: Java library -> Irkut -> Java client.
INTEROP="$ROOT/examples/gradle-java-interop"
LIB="$INTEROP/libs/example-java-api.jar"
./irkut собрать --project "$INTEROP" --output "$TMP/classes" --classpath "$LIB" --gradle-classes > /dev/null
javac --release 27 -encoding UTF-8 -cp "$TMP/classes" -d "$TMP/classes" "$INTEROP/src/main/java/client/JavaClient.java"
[ "$(java -Xverify:all -cp "$TMP/classes:$LIB" client.JavaClient)" = '42' ] || fail 'Java interop / verifier'
# Java generic bounds must be checked before erasure.
mkdir -p "$TMP/java_generic"
cat > "$TMP/GenericApi.java" <<'JAVA'
package apitest;
import java.util.*;
public final class GenericApi {
  public static List<Integer> integers(){return Arrays.asList(1,2,3);}
  public static List<String> strings(){return Arrays.asList("a");}
  public static double sum(List<? extends Number> x) {return x.stream().mapToDouble(Number::doubleValue).sum();}
}
JAVA
javac --release 27 -d "$TMP/java_generic" "$TMP/GenericApi.java"
cat > "$TMP/valid_generic.irk" <<'IRK'
подключить apitest.GenericApi
пусть числа = GenericApi.integers()
вывести(GenericApi.sum(числа))
IRK
cat > "$TMP/invalid_generic.irk" <<'IRK'
подключить apitest.GenericApi
пусть строки = GenericApi.strings()
вывести(GenericApi.sum(строки))
IRK
./irkut проверить "$TMP/valid_generic.irk" --classpath "$TMP/java_generic" >/dev/null || fail 'Совместимый Java wildcard отклонён'
if ./irkut проверить "$TMP/invalid_generic.irk" --classpath "$TMP/java_generic" >/dev/null 2>&1; then fail 'Несовместимый Java wildcard принят'; fi
# Compiler-wide local-flow and nullable scalar-replacement checks. Optimized and
# non-optimized programs must retain identical values and reference identity.
cat > "$TMP/local_flow.irk" <<'IRK'
перем значение: целое32 = 1
если значение == 1 { значение = 4 } иначе { значение = 7 }
вывести(значение)
если значение == 99 { значение = 5 } иначе { значение = 5 }
вывести(значение)
перем повтор = 0
пока повтор < 4 { значение += 1; повтор += 1 }
вывести(значение)
IRK
EXPECTED=$'4\n5\n9'
[ "$(./irkut запустить "$TMP/local_flow.irk")" = "$EXPECTED" ] || fail 'Local-flow analysis'
[ "$(./irkut запустить "$TMP/local_flow.irk" --no-opt)" = "$EXPECTED" ] || fail 'Local-flow parity'
cat > "$TMP/nullable_scalar.irk" <<'IRK'
функция вычислить(повторы: целое32): целое32 {
    перем число: целое32? = 1000
    перем сумма: целое32 = 0
    перем i: целое32 = 0
    пока i < повторы {
        число = (число ?? 0) + 1
        сумма += число ?? 0
        i += 1
    }
    вернуть сумма
}
вывести(вычислить(500))
перем значение: целое32? = 1000
вывести(значение === значение)
IRK
EXPECTED=$'625250\ntrue'
[ "$(./irkut запустить "$TMP/nullable_scalar.irk")" = "$EXPECTED" ] || fail 'Nullable scalar / identity'
[ "$(./irkut запустить "$TMP/nullable_scalar.irk" --no-opt)" = "$EXPECTED" ] || fail 'Nullable scalar parity'
# Flow-sensitive IR and dead-store elimination: changes to a reachable branch
# must propagate, while effects, exceptions and captured locals stay observable.
cat > "$TMP/flow_dce.irk" <<'IRK'
функция результат(): целое32 {
    перем значение: целое32 = 3
    значение = 10
    значение = 20
    если значение == 20 { значение = 4 } иначе { значение = 99 }
    если значение == 4 { значение = 7 }
    вернуть значение
}
вывести(результат())
IRK
[ "$(./irkut запустить "$TMP/flow_dce.irk")" = '7' ] || fail 'Flow-sensitive IR / overwritten stores'
[ "$(./irkut запустить "$TMP/flow_dce.irk" --no-opt)" = '7' ] || fail 'Flow-sensitive IR parity'
cat > "$TMP/dce_effect.irk" <<'IRK'
функция эффект(): целое32 { вывести("эффект"); вернуть 12 }
функция результат(): целое32 {
    пусть ненужное: целое32 = эффект()
    вернуть 3
}
вывести(результат())
IRK
EXPECTED=$'эффект\n3'
[ "$(./irkut запустить "$TMP/dce_effect.irk")" = "$EXPECTED" ] || fail 'Effectful dead store was removed'
[ "$(./irkut запустить "$TMP/dce_effect.irk" --no-opt)" = "$EXPECTED" ] || fail 'Effectful dead store parity'
# Nullable two-slot specialization: local variables may alternate between a
# primitive and `пусто`. Their observable behavior must match the boxed form.
cat > "$TMP/nullable_pair.irk" <<'IRK'
перем а: целое32? = пусто
вывести(а ?? -1)
а = 1000
вывести(а ?? -1)
а = пусто
вывести(а ?? -1)
перем б: целое64? = пусто
б = целое64(12345678999)
вывести(б ?? целое64(0))
б = пусто
вывести(б ?? целое64(0))
перем в: дробное32? = пусто
в = дробное32(2.5)
вывести(в ?? дробное32(0.5))
в = пусто
вывести(в ?? дробное32(0.5))
перем г: дробное64? = пусто
г = дробное64(7.25)
вывести(г ?? дробное64(0.25))
г = пусто
вывести(г ?? дробное64(0.25))
перем д: логическое? = пусто
д = истина
вывести(д ?? ложь)
д = пусто
вывести(д ?? ложь)
перем идентичность: целое32? = 1000
вывести(идентичность === идентичность)
IRK
EXPECTED=$'-1\n1000\n-1\n12345678999\n0\n2.5\n0.5\n7.25\n0.25\ntrue\nfalse\ntrue'
[ "$(./irkut запустить "$TMP/nullable_pair.irk")" = "$EXPECTED" ] || fail 'Nullable pair semantics'
[ "$(./irkut запустить "$TMP/nullable_pair.irk" --no-opt)" = "$EXPECTED" ] || fail 'Nullable pair parity'
  

# Modern JVM string-concat call sites must preserve Java interop side-effect order.
mkdir -p "$TMP/concat-probe/probe"
cat > "$TMP/concat-probe/probe/Probe.java" <<'JAVA'
package probe;
public final class Probe {
 public static Object obj() {
   System.out.println("создан");
   return new Object() { @Override public String toString() {
     System.out.println("toString");return "X";
   }};
 }
 public static String side() {System.out.println("side");return "Y";}
}
JAVA
javac --release 27 -encoding UTF-8 -d "$TMP/concat-probe" "$TMP/concat-probe/probe/Probe.java"
cat > "$TMP/concat-probe.irk" <<'IRK'
подключить probe.Probe
пусть значение: строка? = пусто
вывести("A" + Probe.obj() + Probe.side() + "Z")
вывести(ф"n={значение}:ok")
пусть f = (х: целое32) => х * 2
вывести("L" + f(3) + "R" + f(4))
IRK
EXPECTED=$'создан\ntoString\nside\nAXYZ\nn=null:ok\nL6R8'
[ "$(./irkut запустить "$TMP/concat-probe.irk" --classpath "$TMP/concat-probe")" = "$EXPECTED" ] || fail 'StringConcatFactory / порядок эффектов'
[ "$(./irkut запустить "$TMP/concat-probe.irk" --classpath "$TMP/concat-probe" --no-opt)" = "$EXPECTED" ] || fail 'StringConcatFactory parity'
cat > "$TMP/branch-refine.irk" <<'IRK'
функция путь(х: целое32): целое32 {
    перем число: целое32 = 4
    если х == 5 { число = 7; вернуть 1 }
    вернуть число * 2
}
функция результат(х: целое32): целое32 {
    если х == 7 { вернуть х * 3 } иначе { вернуть х * 2 }
}
вывести(путь(5))
вывести(путь(8))
вывести(результат(7))
вывести(результат(4))
IRK
EXPECTED=$'1\n8\n21\n8'
[ "$(./irkut запустить "$TMP/branch-refine.irk")" = "$EXPECTED" ] || fail 'Path-sensitive flow optimization'
[ "$(./irkut запустить "$TMP/branch-refine.irk" --no-opt)" = "$EXPECTED" ] || fail 'Path-sensitive flow parity'
# Nullable primitive presence comparisons must not change the result, including
# identity operators with literal null and the reversed operand order.
cat > "$TMP/nullable-presence.irk" <<'IRK'
перем х: целое32? = пусто
вывести(х == пусто)
вывести(пусто == х)
вывести(х != пусто)
вывести(пусто != х)
вывести(х === пусто)
вывести(пусто !== х)
вывести(х ?? -1)
х = 1000
вывести(х == пусто)
вывести(пусто == х)
вывести(х != пусто)
вывести(пусто != х)
вывести(х === пусто)
вывести(пусто !== х)
вывести(х ?? -1)
х = пусто
вывести(х == пусто)
вывести(х ?? -1)
IRK
EXPECTED=$'true\ntrue\nfalse\nfalse\ntrue\nfalse\n-1\nfalse\nfalse\ntrue\ntrue\nfalse\ntrue\n1000\ntrue\n-1'
[ "$(./irkut запустить "$TMP/nullable-presence.irk")" = "$EXPECTED" ] || fail 'Nullable null-comparison optimization'
[ "$(./irkut запустить "$TMP/nullable-presence.irk" --no-opt)" = "$EXPECTED" ] || fail 'Nullable null-comparison parity'

# Closed pure wrapper chains can fold at compile time; impure arguments must
# still execute once before an ordinary call.
cat > "$TMP/interprocedural-chain.irk" <<'IRK'
функция тройной(х: целое32): целое32 = х * 3
функция передать(х: целое32): целое32 = тройной(х)
функция обертка(х: целое32): целое32 = передать(х)
функция с_эффектом(): целое32 { вывести("действие"); вернуть 2 }
вывести(обертка(7))
вывести(обертка(с_эффектом()))
IRK
EXPECTED=$'21\nдействие\n6'
[ "$(./irkut запустить "$TMP/interprocedural-chain.irk")" = "$EXPECTED" ] || fail 'Interprocedural wrapper chain'
[ "$(./irkut запустить "$TMP/interprocedural-chain.irk" --no-opt)" = "$EXPECTED" ] || fail 'Interprocedural wrapper parity'

# Nested pure calls inside arithmetic expressions can be folded, while
# impure actual arguments must be evaluated exactly once in their original order.
cat > "$TMP/nested-pure.irk" <<'IRK'
функция удвоить(х: целое32): целое32 = х * 2
функция добавить(х: целое32): целое32 = удвоить(х) + 1
функция цепь(х: целое32): целое32 = добавить(х) * 3 + удвоить(х)
функция эффект(): целое32 { вывести("эффект"); вернуть 2 }
вывести(цепь(7))
вывести(цепь(эффект()))
IRK
EXPECTED=$'59\nэффект\n19'
[ "$(./irkut запустить "$TMP/nested-pure.irk")" = "$EXPECTED" ] || fail 'Nested pure interprocedural expressions'
[ "$(./irkut запустить "$TMP/nested-pure.irk" --no-opt)" = "$EXPECTED" ] || fail 'Nested pure interprocedural parity'
# Phi nodes must never preserve stale constants when a variable is modified
# across a conditional join or a loop back-edge.
cat > "$TMP/ssa-phi.irk" <<'IRK'
функция ветка(флаг: логическое): целое32 {
    перем значение: целое32 = 10
    если флаг { значение = 5 } иначе { значение = 7 }
    перем i: целое32 = 0
    пока i < 3 { значение += 1; i += 1 }
    вернуть значение
}
вывести(ветка(истина))
вывести(ветка(ложь))
IRK
EXPECTED=$'8\n10'
[ "$(./irkut запустить "$TMP/ssa-phi.irk")" = "$EXPECTED" ] || fail 'SSA phi propagation'
[ "$(./irkut запустить "$TMP/ssa-phi.irk" --no-opt)" = "$EXPECTED" ] || fail 'SSA phi parity'

# SSA dominator scalability guard: hundreds of branch joins must compile
# without allocating quadratic ancestor sets; both optimizer modes agree.
{
    echo 'перем х: целое32 = 0'
    for ((idx=0; idx<180; idx++)); do
        printf 'если х == %d { х += 1 } иначе { х += 2 }\n' "$idx"
    done
    echo 'вывести(х)'
} > "$TMP/ssa-scale.irk"
[ "$(./irkut запустить "$TMP/ssa-scale.irk")" = '180' ] || fail 'SSA branch scalability'
[ "$(./irkut запустить "$TMP/ssa-scale.irk" --no-opt)" = '180' ] || fail 'SSA scalability parity'

# Stage 2 Block 2: universal Java/Irkut SAM lambdas, closures, mutable captures,
# type tests (`является`), safe/unsafe casts (`как`, `как?`), and JPMS module-path/jvm-args.
cat > "$TMP/stage2_block2_sam.irk" <<'IRK'
подключить java.lang.Object
подключить java.lang.Runnable
подключить java.util.ArrayList
подключить java.util.HashMap
подключить java.util.function.BiFunction
подключить java.util.function.Function
подключить java.util.function.Predicate
подключить java.util.function.Supplier

интерфейс Преобразователь<А, Б> {
    функция применить(х: А): Б
}

функция применитьК(п: Преобразователь<строка, целое32>, s: строка): целое32 = п.применить(s)

класс Счётчик {
    свойство значение: целое32 перем = 0
    свойство шаг: Runnable пусть = () -> { это.значение += 2 }
    создать() {}
    функция добавитьЧерезВлож(д: целое32): ничего {
        пусть внеш: Runnable = () -> {
            пусть внутр: Runnable = () -> { это.значение += д }
            внутр.run()
        }
        внеш.run()
    }
}

пусть список = новый ArrayList<строка>()
список.add("длинное")
список.add("да")
список.add("слово")
список.sort((а, б) -> а.length() - б.length())
перем лог: строка = ""
список.forEach(э -> {
    лог = лог + э + ";"
})
вывести(лог)
список.removeIf(х -> х.length() < 3)
вывести(список.size())

пусть fn: Function<строка, целое32> = s -> s.length()
пусть bi: BiFunction<целое32, целое32, строка> = (а, б) -> ф"{а}:{б}"
пусть pr: Predicate<целое32> = х -> х > 5
пусть sup: Supplier<Object> = () -> 42
вывести(fn.apply("Иркут") + "," + bi.apply(2, 3) + "," + pr.test(7) + "," + sup.get())
вывести(применитьК(s -> s.length() * 2, "код"))

перем mLong: целое64 = целое64(10000000000)
перем mStr: строка = "a"
перем finallyHits: целое32 = 0
пусть tf: Function<целое32, строка> = х -> {
    попробовать {
        mLong += целое64(х)
        mStr = mStr + "b"
        если х < 0 { вернуть "neg" }
        вернуть "pos"
    } наконец {
        finallyHits += 1
    }
}
вывести(tf.apply(-1) + "," + tf.apply(5) + "," + mLong + "," + mStr + "," + finallyHits)

пусть сч = новый Счётчик()
сч.шаг.run()
сч.добавитьЧерезВлож(7)
вывести(сч.значение)

пусть карта = новый HashMap<строка, целое32>()
карта.put("ок", 10)
перем сумма: целое32 = 0
карта.forEach((к, з) -> { сумма += з + к.length() })
вывести(сумма)
IRK
EXPECTED=$'да;слово;длинное;\n2\n5,2:3,true,42\n6\nneg,pos,10000000004,abb,2\n9\n12'
[ "$(./irkut запустить "$TMP/stage2_block2_sam.irk")" = "$EXPECTED" ] || fail 'Stage 2 Block 2 SAM/closures'
[ "$(./irkut запустить "$TMP/stage2_block2_sam.irk" --no-opt)" = "$EXPECTED" ] || fail 'Stage 2 Block 2 SAM/closures parity'

cat > "$TMP/stage2_block2_casts.irk" <<'IRK'
подключить java.lang.ClassCastException
подключить java.lang.Object

интерфейс Голос { функция сказать(): строка }
класс База { свойство имя: строка пусть; создать(и: строка) { это.имя = и } }
класс Кот наследует База реализует Голос {
    создать(и: строка) { родитель(и) }
    функция сказать(): строка = "мяу:" + это.имя
}
класс Пёс наследует База { создать(и: строка) { родитель(и) } }

пусть б: База = новый Кот("Барсик")
пусть пуст: База? = пусто
вывести((б является Кот) + "," + (б является Голос) + "," + (б является Пёс) + "," + (пуст является База))
вывести((б как Голос).сказать())
вывести(((б как? Голос)?.сказать() ?? "нет") + "|" + ((б как? Пёс)?.имя ?? "нет"))
вывести((42 как целое64) + "," + (3.9 как целое32) + "," + (65 как символ))
пусть obj: Object = "привет" как Object
вывести((obj как? строка) ?? "нет")
вывести((obj как? целое32) ?? -1)
перем caught: логическое = ложь
попробовать {
    пусть плохо: Пёс = б как Пёс
    вывести(плохо.имя)
} поймать (е: ClassCastException) {
    caught = истина
}
вывести(caught)
IRK
EXPECTED=$'true,true,false,false\nмяу:Барсик\nмяу:Барсик|нет\n42,3,A\nпривет\n-1\ntrue'
[ "$(./irkut запустить "$TMP/stage2_block2_casts.irk")" = "$EXPECTED" ] || fail 'Stage 2 Block 2 type tests/casts'
[ "$(./irkut запустить "$TMP/stage2_block2_casts.irk" --no-opt)" = "$EXPECTED" ] || fail 'Stage 2 Block 2 type tests/casts parity'
printf 'пусть х = истина как целое32\nвывести(х)\n' > "$TMP/stage2_block2_bad_cast.irk"
if ./irkut проверить "$TMP/stage2_block2_bad_cast.irk" >/dev/null 2>&1; then fail 'Недопустимый cast bool->int должен отклоняться'; fi

# JPMS --module-path, --add-modules, --jvm-arg and irk.toml build.module_path/add_modules/jvm_args
mkdir -p "$TMP/jpms/src/demo.mod/demo/api" "$TMP/jpms/classes/demo.mod" "$TMP/jpms/mods" "$TMP/jpms/proj/src/main/irk"
cat > "$TMP/jpms/src/demo.mod/module-info.java" <<'JAVA'
module demo.mod { exports demo.api; }
JAVA
cat > "$TMP/jpms/src/demo.mod/demo/api/ModApi.java" <<'JAVA'
package demo.api;
import java.util.function.Function;
public class ModApi {
    public static String run(String v, Function<String, String> f) {
        return f.apply(v) + ":" + System.getProperty("irk.test.prop", "none");
    }
}
JAVA
javac --release 27 -encoding UTF-8 -d "$TMP/jpms/classes/demo.mod" \
    "$TMP/jpms/src/demo.mod/module-info.java" "$TMP/jpms/src/demo.mod/demo/api/ModApi.java"
jar --create --file "$TMP/jpms/mods/demo.mod.jar" -C "$TMP/jpms/classes/demo.mod" .
cat > "$TMP/jpms/proj/irk.toml" <<'TOML'
[project]
name = "jpms_demo"
version = "1.0.0"
kind = "application"

[build]
target = "jvm"
jvm_target = 27
entry = "src/main/irk/Главный.irk"
module_path = "../mods"
add_modules = "demo.mod"
jvm_args = ["-Dirk.test.prop=ok_toml"]
TOML
cat > "$TMP/jpms/proj/src/main/irk/Главный.irk" <<'IRK'
подключить demo.api.ModApi
вывести(ModApi.run("Иркут", s -> "[" + s + "]"))
IRK
[ "$(./irkut запустить --project "$TMP/jpms/proj")" = '[Иркут]:ok_toml' ] || fail 'JPMS irk.toml module_path/add_modules/jvm_args'
[ "$(./irkut запустить "$TMP/jpms/proj/src/main/irk/Главный.irk" --module-path "$TMP/jpms/mods" --add-modules demo.mod --jvm-arg -Dirk.test.prop=ok_cli)" = '[Иркут]:ok_cli' ] || fail 'JPMS CLI module-path/add-modules/jvm-arg'

# Stage 3 Block 3: Enums, exhaustive when, Irkut object arrays
cat > "$TMP/stage3_block3_enums.irk" <<'IRK'
подключить java.time.DayOfWeek

перечисление Цвет {
    КРАСНЫЙ(255, 0, 0),
    ЗЕЛЁНЫЙ(0, 255, 0),
    СИНИЙ(0, 0, 255),
    СЕРЫЙ(128);

    свойство r: целое32 пусть
    свойство g: целое32 пусть
    свойство b: целое32 пусть

    создать(r: целое32, g: целое32, b: целое32) {
        это.r = r
        это.g = g
        это.b = b
    }
    создать(v: целое32) {
        это(v, v, v)
    }

    функция сумма(): целое32 = это.r + это.g + это.b
    общий функция поИмени(s: строка): Цвет = Цвет.valueOf(s)
}

перем имена: строка = ""
для ц в Цвет.values() {
    имена += ц.name() + ":" + ц.ordinal() + "=" + ц.сумма() + ";"
}
вывести(имена)

пусть синий = Цвет.поИмени("СИНИЙ")
пусть метка = выбор (синий) {
    Цвет.КРАСНЫЙ -> "R"
    Цвет.ЗЕЛЁНЫЙ -> "G"
    Цвет.СИНИЙ -> "B"
    Цвет.СЕРЫЙ -> "S"
}
вывести(метка)

пусть день = DayOfWeek.FRIDAY
пусть типДня = выбор (день) {
    DayOfWeek.SATURDAY, DayOfWeek.SUNDAY -> "выходной"
    DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY -> "будний"
}
вывести(типДня)

пусть палитра = новый Цвет[2]
палитра[0] = Цвет.КРАСНЫЙ
палитра[1] = Цвет.СЕРЫЙ
перем суммаЦветов: целое32 = 0
для ц в палитра {
    суммаЦветов += ц.сумма()
}
вывести(ф"len={палитра.размер},sum={суммаЦветов},first={палитра[0].name()}")
IRK
EXPECTED=$'КРАСНЫЙ:0=255;ЗЕЛЁНЫЙ:1=255;СИНИЙ:2=255;СЕРЫЙ:3=384;\nB\nбудний\nlen=2,sum=639,first=КРАСНЫЙ'
[ "$(./irkut запустить "$TMP/stage3_block3_enums.irk" --jvm-arg -Xverify:all)" = "$EXPECTED" ] || fail 'Stage 3 Block 3 enums'
[ "$(./irkut запустить "$TMP/stage3_block3_enums.irk" --no-opt --jvm-arg -Xverify:all)" = "$EXPECTED" ] || fail 'Stage 3 Block 3 enums parity'

cat > "$TMP/stage3_block3_bad_enum_when.irk" <<'IRK'
перечисление Знак { ПЛЮС, МИНУС }
пусть з = Знак.ПЛЮС
пусть с = выбор (з) { Знак.ПЛЮС -> "+" }
вывести(с)
IRK
if ./irkut проверить "$TMP/stage3_block3_bad_enum_when.irk" >/dev/null 2>&1; then fail 'Неисчерпывающий выбор по enum должен отклоняться'; fi

cat > "$TMP/stage3_block3_bad_enum_new.irk" <<'IRK'
перечисление Знак { ПЛЮС, МИНУС }
пусть з = новый Знак()
вывести(з)
IRK
if ./irkut проверить "$TMP/stage3_block3_bad_enum_new.irk" >/dev/null 2>&1; then fail 'новый Enum() должен отклоняться'; fi

# Stage 3 Block 3: Overloaded & private/protected constructors, this(...) & overloaded super(...)
cat > "$TMP/stage3_block3_ctors.irk" <<'IRK'
класс Прямоугольник {
    свойство ш: целое32 пусть
    свойство в: целое32 пусть
    свойство тег: строка пусть

    приватный создать(ш: целое32, в: целое32, тег: строка) {
        это.ш = ш
        это.в = в
        это.тег = тег
    }
    создать(ш: целое32, в: целое32) {
        это(ш, в, "rect")
    }
    создать(сторона: целое32) {
        это(сторона, сторона)
    }
    создать() {
        это(5)
    }
    защищённый создать(тег: строка) {
        это(2, 3, тег)
    }

    общий функция особый(ш: целое32, в: целое32): Прямоугольник = новый Прямоугольник(ш, в, "secret")
    функция опис(): строка = ф"{это.тег}:{это.ш}x{это.в}"
}

класс Квадрат наследует Прямоугольник {
    создать(с: целое32) { родитель(с) }
    создать(тег: строка) { родитель(тег) }
}

пусть а = новый Прямоугольник()
пусть б = новый Прямоугольник(7)
пусть в = новый Прямоугольник(3, 4)
пусть г = Прямоугольник.особый(8, 9)
пусть д = новый Квадрат(6)
пусть е = новый Квадрат("sub")
вывести(а.опис() + "|" + б.опис() + "|" + в.опис() + "|" + г.опис() + "|" + д.опис() + "|" + е.опис())
IRK
EXPECTED='rect:5x5|rect:7x7|rect:3x4|secret:8x9|rect:6x6|sub:2x3'
[ "$(./irkut запустить "$TMP/stage3_block3_ctors.irk" --jvm-arg -Xverify:all)" = "$EXPECTED" ] || fail 'Stage 3 Block 3 overloaded/visibility ctors'
[ "$(./irkut запустить "$TMP/stage3_block3_ctors.irk" --no-opt --jvm-arg -Xverify:all)" = "$EXPECTED" ] || fail 'Stage 3 Block 3 overloaded/visibility ctors parity'

cat > "$TMP/stage3_block3_bad_ctor_cycle.irk" <<'IRK'
класс Цикл {
    создать() { это(1) }
    создать(x: целое32) { это() }
}
вывести(новый Цикл())
IRK
if ./irkut проверить "$TMP/stage3_block3_bad_ctor_cycle.irk" >/dev/null 2>&1; then fail 'Цикл делегирования конструкторов должен отклоняться'; fi

cat > "$TMP/stage3_block3_bad_ctor_priv.irk" <<'IRK'
класс Секрет {
    приватный создать(x: целое32) {}
}
пусть с = новый Секрет(1)
вывести(с)
IRK
if ./irkut проверить "$TMP/stage3_block3_bad_ctor_priv.irk" >/dev/null 2>&1; then fail 'Вызов скрытого конструктора снаружи должен отклоняться'; fi

# Stage 3 Block 3: Pattern matching `выбор` (stmt & expr, smart-casts, nested block bodies, boolean exhaustive)
cat > "$TMP/stage3_block3_when.irk" <<'IRK'
подключить java.lang.Object

класс Зверь { свойство имя: строка пусть; создать(и: строка) { это.имя = и } }
класс Кот наследует Зверь {
    создать(и: строка) { родитель(и) }
    функция мяу(): строка = "мяу:" + это.имя
}
класс Пёс наследует Зверь {
    создать(и: строка) { родитель(и) }
    функция гав(): строка = "гав:" + это.имя
}

функция сложить(база: целое32, добавка: целое32): целое32 = база + добавка

функция описать(об: Object?): строка {
    вернуть выбор (об) {
        пусто -> "пусто"
        является строка -> "стр:" + об.length()
        является Кот -> об.мяу()
        является Пёс -> {
            перем рез = об.гав()
            если рез.length() > 3 {
                рез += "!"
            }
            рез
        }
        иначе -> "другое"
    }
}

вывести(описать(пусто) + "|" + описать("Иркут" как Object) + "|" + описать(новый Кот("Мурзик") как Object) + "|" + описать(новый Пёс("Шарик") как Object))

функция оценка(n: целое32): строка = выбор (n) {
    1, 2 -> "низко"
    3, 4 -> "средне"
    5 -> "отлично"
    иначе -> "вне"
}
вывести(оценка(2) + "," + оценка(3) + "," + оценка(5) + "," + оценка(9))

перем стат: строка = ""
выбор {
    10 > 20 -> { стат = "нет" }
    2 + 2 == 4 -> { стат = "верно" }
    иначе -> { стат = "иначе" }
}
вывести(стат)

функция даНет(ф: логическое): строка = выбор (ф) {
    истина -> "ДА"
    ложь -> "НЕТ"
}
вывести(даНет(истина) + "/" + даНет(ложь))

пусть вложенный = сложить(100, выбор (4) {
    1, 2 -> 10
    3, 4 -> {
        перем к = 20
        если к > 10 { к += 5 }
        к
    }
    иначе -> 0
})
вывести(вложенный)
IRK
EXPECTED=$'пусто|стр:5|мяу:Мурзик|гав:Шарик!\nнизко,средне,отлично,вне\nверно\nДА/НЕТ\n125'
[ "$(./irkut запустить "$TMP/stage3_block3_when.irk" --jvm-arg -Xverify:all)" = "$EXPECTED" ] || fail 'Stage 3 Block 3 when stmt/expr'
[ "$(./irkut запустить "$TMP/stage3_block3_when.irk" --no-opt --jvm-arg -Xverify:all)" = "$EXPECTED" ] || fail 'Stage 3 Block 3 when stmt/expr parity'

# Stage 3 Block 3: Anonymous classes (Irkut/Java interfaces & classes, captures, nested lambda)
cat > "$TMP/stage3_block3_anon.irk" <<'IRK'
подключить java.lang.Runnable
подключить java.lang.Object

интерфейс Действие {
    функция выполнить(x: целое32): целое32
}

класс Основа {
    свойство шаг: целое32 пусть
    создать(шаг: целое32 = 10) { это.шаг = шаг }
    функция выч(x: целое32): целое32 = x + это.шаг
}

пусть множитель = 3
перем счётчик: целое32 = 1
перем метка: строка = "a"

пусть д: Действие = новый Действие {
    свойство сдвиг: целое32 пусть = 2
    функция выполнить(x: целое32): целое32 {
        счётчик += x
        метка = метка + "b"
        пусть внутренний: Runnable = () -> { счётчик += 1 }
        внутренний.run()
        вернуть x * множитель + это.сдвиг
    }
}

пусть о1: Основа = новый Основа(5) {
    переопределить функция выч(x: целое32): целое32 = родитель.выч(x) * 2
}
пусть о2: Основа = новый Основа() {
    переопределить функция выч(x: целое32): целое32 = родитель.выч(x) + 1
}
пусть javaObj: Object = новый Object() {
    переопределить функция toString(): строка = "anon:" + счётчик
}

вывести(ф"{д.выполнить(4)},{счётчик},{метка},{о1.выч(3)},{о2.выч(3)},{javaObj.toString()}")
IRK
EXPECTED='14,6,ab,16,14,anon:6'
[ "$(./irkut запустить "$TMP/stage3_block3_anon.irk" --jvm-arg -Xverify:all)" = "$EXPECTED" ] || fail 'Stage 3 Block 3 anonymous classes'
[ "$(./irkut запустить "$TMP/stage3_block3_anon.irk" --no-opt --jvm-arg -Xverify:all)" = "$EXPECTED" ] || fail 'Stage 3 Block 3 anonymous classes parity'

# Stage 3 Block 3: Method & constructor references
cat > "$TMP/stage3_block3_mref.irk" <<'IRK'
подключить java.lang.Math
подключить java.util.ArrayList
подключить java.util.function.Function
подключить java.util.function.IntUnaryOperator
подключить java.util.function.IntFunction
подключить java.util.function.BiFunction
подключить java.util.function.Consumer
подключить java.util.function.Supplier

класс Точка {
    свойство x: целое32 пусть
    создать(x: целое32) { это.x = x }
    создать() { это(42) }
}

функция удвоить(n: целое32): целое32 = n * 2

класс Счёт {
    общий свойство evalCount: целое32 перем = 0
}
пусть список = новый ArrayList<строка>()
функция датьСписок(сп: ArrayList<строка>): ArrayList<строка> {
    Счёт.evalCount += 1
    вернуть сп
}

пусть модуль: IntUnaryOperator = Math::abs
пусть длина: Function<строка, целое32> = строка::length
пусть сравн: BiFunction<строка, строка, целое32> = строка::compareTo
пусть добавить: Consumer<строка> = датьСписок(список)::add
пусть создатьТ: Function<целое32, Точка> = Точка::новый
пусть создатьПоУмолч: Supplier<Точка> = Точка::новый
пусть создатьМассив: IntFunction<целое32[]> = целое32[]::новый
пусть удв: IntUnaryOperator = ::удвоить

добавить.accept("раз")
добавить.accept("два")
пусть арр = проверить_не_пусто(создатьМассив.apply(3))
пусть т1 = проверить_не_пусто(создатьТ.apply(7))
пусть т2 = проверить_не_пусто(создатьПоУмолч.get())
пусть дл = длина.apply("Иркут")
пусть ср = сравн.apply("а", "а")
вывести(ф"{модуль.applyAsInt(-9)},{дл},{ср},{список.size()},{Счёт.evalCount},{т1.x},{т2.x},{арр.length},{удв.applyAsInt(11)}")
IRK
EXPECTED='9,5,0,2,1,7,42,3,22'
[ "$(./irkut запустить "$TMP/stage3_block3_mref.irk" --jvm-arg -Xverify:all)" = "$EXPECTED" ] || fail 'Stage 3 Block 3 method/ctor refs'
[ "$(./irkut запустить "$TMP/stage3_block3_mref.irk" --no-opt --jvm-arg -Xverify:all)" = "$EXPECTED" ] || fail 'Stage 3 Block 3 method/ctor refs parity'

# Stage 3 Block 3: Direct Java array for-each & compound index assignments (single evaluation + branching RHS)
cat > "$TMP/stage3_block3_arrays_compound.irk" <<'IRK'
подключить иркут.коллекции.*

пусть числа = новый целое32[3]
числа[0] = 10
числа[1] = 20
числа[2] = 30

класс СчётВызовов {
    общий свойство rCalls: целое32 перем = 0
    общий свойство iCalls: целое32 перем = 0
}
функция getArr(a: целое32[]): целое32[] { СчётВызовов.rCalls += 1; вернуть a }
функция getIdx(i: целое32): целое32 { СчётВызовов.iCalls += 1; вернуть i }

getArr(числа)[getIdx(1)] += выбор (истина) { истина -> 5; ложь -> 0 }
числа[2] *= 2

перем сумма: целое32 = 0
для x в числа { сумма += x }

пусть слова = новый строка[2]
слова[0] = "Ир"
слова[1] = "кут"
слова[0] += "!"
перем склейка: строка = ""
для s в слова { склейка += s }

пусть сп: Список<целое32> = [1, 2, 3]
сп[1] += 10
пусть мс: Массив<целое32> = [4, 5]
мс[0] *= 3
пусть сл = новый Словарь<строка, целое32>()
сл["a"] = 7
сл["a"] += 8

пусть значСл = сл["a"]
вывести(ф"sum={сумма},calls={СчётВызовов.rCalls}:{СчётВызовов.iCalls},str={склейка},list={сп[1]},arr={мс[0]},map={значСл}")
IRK
EXPECTED='sum=95,calls=1:1,str=Ир!кут,list=12,arr=12,map=15'
[ "$(./irkut запустить "$TMP/stage3_block3_arrays_compound.irk" --jvm-arg -Xverify:all)" = "$EXPECTED" ] || fail 'Stage 3 Block 3 Java array for-each and compound index assign'
[ "$(./irkut запустить "$TMP/stage3_block3_arrays_compound.irk" --no-opt --jvm-arg -Xverify:all)" = "$EXPECTED" ] || fail 'Stage 3 Block 3 Java array for-each and compound index assign parity'

# Stage 3 Block 3: @Repeatable Java annotations
mkdir -p "$TMP/repeat_ann/src/ann" "$TMP/repeat_ann/classes"
cat > "$TMP/repeat_ann/src/ann/Tags.java" <<'JAVA'
package ann;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface Tags {
    Tag[] value();
}
JAVA
cat > "$TMP/repeat_ann/src/ann/Tag.java" <<'JAVA'
package ann;
import java.lang.annotation.*;
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@Repeatable(Tags.class)
public @interface Tag {
    String value();
}
JAVA
javac --release 27 -encoding UTF-8 -d "$TMP/repeat_ann/classes" \
    "$TMP/repeat_ann/src/ann/Tags.java" "$TMP/repeat_ann/src/ann/Tag.java"
cat > "$TMP/repeat_ann/Main.irk" <<'IRK'
подключить ann.Tag

@Tag("первый")
@Tag("второй")
класс Помеченный {
    @Tag("м1")
    @Tag("м2")
    функция тест(): целое32 = 1
}

пусть аннотКласса = проверить_не_пусто(Помеченный.class.getAnnotationsByType(Tag.class))
перем рез: строка = ""
для т в аннотКласса {
    рез += (т как Tag).value() + ","
}
пусть метод = проверить_не_пусто(Помеченный.class.getDeclaredMethod("тест"))
пусть аннотМетода = проверить_не_пусто(метод.getAnnotationsByType(Tag.class))
для т в аннотМетода {
    рез += (т как Tag).value() + ";"
}
вывести(рез)
IRK
EXPECTED='первый,второй,м1;м2;'
[ "$(./irkut запустить "$TMP/repeat_ann/Main.irk" --classpath "$TMP/repeat_ann/classes" --jvm-arg -Xverify:all)" = "$EXPECTED" ] || fail 'Stage 3 Block 3 @Repeatable annotations'
[ "$(./irkut запустить "$TMP/repeat_ann/Main.irk" --classpath "$TMP/repeat_ann/classes" --no-opt --jvm-arg -Xverify:all)" = "$EXPECTED" ] || fail 'Stage 3 Block 3 @Repeatable annotations parity'

"$ROOT/scripts/java-interop-smoke.sh"
"$ROOT/scripts/java-field-compound-smoke.sh"
"$ROOT/scripts/java-platform-null-smoke.sh"
"$ROOT/scripts/java-cross-module-smoke.sh"
"$ROOT/scripts/assignment-order-smoke.sh"
"$ROOT/scripts/java-generics-smoke.sh"
"$ROOT/scripts/block1-smoke.sh"
"$ROOT/scripts/block1-binary-smoke.sh"
"$ROOT/scripts/block1-final-smoke.sh"
echo 'Релизная проверка Иркута 2.1.0 (Блок 1) пройдена.'
