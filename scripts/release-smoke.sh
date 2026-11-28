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
[ "$(./irk --version)" = '1.0.0' ] || fail 'Неверная версия CLI'
[ "$(./irk запустить examples/hello.irk)" = $'Привет, Иркут!\nТекущая версия: 1.0.0' ] || fail 'Пример hello.irk'
[ "$(./irk запустить examples/arithmetic.irk)" = $'75\n-3\n2\n2.5' ] || fail 'Арифметика'
[ "$(./irk запустить examples/advanced_functions.irk)" = $'16\n8\n21' ] || fail 'Функции'
[ "$(./irk запустить examples/syntax_variants.irk)" = $'16\n27\n10\n6\n4\n12\n12\n22\n32' ] || fail 'Альтернативные формы функций, методов и лямбд'
# Numeric names: new types are canonical; removed aliases must be rejected.
printf 'пусть х: целое32 = 5\nвывести(х)\n' > "$TMP/numeric_new.irk"
[ "$(./irk запустить "$TMP/numeric_new.irk")" = '5' ] || fail 'Разрядное имя целое32'
printf 'пусть х: целое = 5\nвывести(х)\n' > "$TMP/numeric_old.irk"
if ./irk проверить "$TMP/numeric_old.irk" >/dev/null 2>&1; then fail 'Старое имя целое не должно приниматься'; fi
[ "$(./irk запустить examples/for_range_demo.irk | head -n 1)" = '15' ] || fail 'Диапазоны'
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
[ "$(./irk запустить "$TMP/array_primitive.irk")" = "$EXPECTED" ] || fail 'Typed array fast path'
[ "$(./irk запустить "$TMP/array_primitive.irk" --no-opt)" = "$EXPECTED" ] || fail 'Typed array parity'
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
[ "$(./irk запустить "$TMP/array_read.irk")" = "$EXPECTED" ] || fail 'Primitive array indexed reads'
[ "$(./irk запустить "$TMP/array_read.irk" --no-opt)" = "$EXPECTED" ] || fail 'Primitive array read parity'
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
javac --release 21 -encoding UTF-8 -cp "$ROOT/dist/irkut-compiler.jar" -d "$TMP" "$TMP/ArraySemantics.java"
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
[ "$(./irk запустить "$TMP/ssa_interproc.irk")" = "$EXPECTED" ] || fail 'SSA and interprocedural optimization'
[ "$(./irk запустить "$TMP/ssa_interproc.irk" --no-opt)" = "$EXPECTED" ] || fail 'SSA and interprocedural parity'

./irk создать "$TMP/Пример" > /dev/null
[ "$(./irk запустить --project "$TMP/Пример")" = 'Иркут' ] || fail 'Создание и запуск проекта'
grep -q 'version = "1.0.0"' "$TMP/Пример/irk.toml" || fail 'Версия проекта'
./irk проверить --project "$TMP/Пример" --diagnostics json > "$TMP/result.json"
grep -q '"compiler_version":"1.0.0"' "$TMP/result.json" || fail 'Версия JSON'
grep -q '"success":true' "$TMP/result.json" || fail 'JSON диагностика'
printf '%s\n' 'вывести(НеизвестноеИмя)' > "$TMP/ошибка.irk"
if ./irk проверить "$TMP/ошибка.irk" --diagnostics json > "$TMP/invalid.json"; then fail 'Ошибочная программа прошла проверку'; fi
grep -q '"success":false' "$TMP/invalid.json" || fail 'Диагностика ошибки'
./irk очистить "$TMP/Пример" > /dev/null
[ ! -d "$TMP/Пример/build" ] || fail 'Очистка проекта'
# Independent JVM interop without requiring Gradle: Java library -> Irkut -> Java client.
INTEROP="$ROOT/examples/gradle-java-interop"
LIB="$INTEROP/libs/example-java-api.jar"
./irk собрать --project "$INTEROP" --output "$TMP/classes" --classpath "$LIB" --gradle-classes > /dev/null
javac --release 21 -encoding UTF-8 -cp "$TMP/classes" -d "$TMP/classes" "$INTEROP/src/main/java/client/JavaClient.java"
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
javac --release 21 -d "$TMP/java_generic" "$TMP/GenericApi.java"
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
./irk проверить "$TMP/valid_generic.irk" --classpath "$TMP/java_generic" >/dev/null || fail 'Совместимый Java wildcard отклонён'
if ./irk проверить "$TMP/invalid_generic.irk" --classpath "$TMP/java_generic" >/dev/null 2>&1; then fail 'Несовместимый Java wildcard принят'; fi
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
[ "$(./irk запустить "$TMP/local_flow.irk")" = "$EXPECTED" ] || fail 'Local-flow analysis'
[ "$(./irk запустить "$TMP/local_flow.irk" --no-opt)" = "$EXPECTED" ] || fail 'Local-flow parity'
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
[ "$(./irk запустить "$TMP/nullable_scalar.irk")" = "$EXPECTED" ] || fail 'Nullable scalar / identity'
[ "$(./irk запустить "$TMP/nullable_scalar.irk" --no-opt)" = "$EXPECTED" ] || fail 'Nullable scalar parity'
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
[ "$(./irk запустить "$TMP/flow_dce.irk")" = '7' ] || fail 'Flow-sensitive IR / overwritten stores'
[ "$(./irk запустить "$TMP/flow_dce.irk" --no-opt)" = '7' ] || fail 'Flow-sensitive IR parity'
cat > "$TMP/dce_effect.irk" <<'IRK'
функция эффект(): целое32 { вывести("эффект"); вернуть 12 }
функция результат(): целое32 {
    пусть ненужное: целое32 = эффект()
    вернуть 3
}
вывести(результат())
IRK
EXPECTED=$'эффект\n3'
[ "$(./irk запустить "$TMP/dce_effect.irk")" = "$EXPECTED" ] || fail 'Effectful dead store was removed'
[ "$(./irk запустить "$TMP/dce_effect.irk" --no-opt)" = "$EXPECTED" ] || fail 'Effectful dead store parity'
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
[ "$(./irk запустить "$TMP/nullable_pair.irk")" = "$EXPECTED" ] || fail 'Nullable pair semantics'
[ "$(./irk запустить "$TMP/nullable_pair.irk" --no-opt)" = "$EXPECTED" ] || fail 'Nullable pair parity'
  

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
javac --release 21 -encoding UTF-8 -d "$TMP/concat-probe" "$TMP/concat-probe/probe/Probe.java"
cat > "$TMP/concat-probe.irk" <<'IRK'
подключить probe.Probe
пусть значение: строка? = пусто
вывести("A" + Probe.obj() + Probe.side() + "Z")
вывести(ф"n={значение}:ok")
пусть f = (х: целое32) => х * 2
вывести("L" + f(3) + "R" + f(4))
IRK
EXPECTED=$'создан\ntoString\nside\nAXYZ\nn=null:ok\nL6R8'
[ "$(./irk запустить "$TMP/concat-probe.irk" --classpath "$TMP/concat-probe")" = "$EXPECTED" ] || fail 'StringConcatFactory / порядок эффектов'
[ "$(./irk запустить "$TMP/concat-probe.irk" --classpath "$TMP/concat-probe" --no-opt)" = "$EXPECTED" ] || fail 'StringConcatFactory parity'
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
[ "$(./irk запустить "$TMP/branch-refine.irk")" = "$EXPECTED" ] || fail 'Path-sensitive flow optimization'
[ "$(./irk запустить "$TMP/branch-refine.irk" --no-opt)" = "$EXPECTED" ] || fail 'Path-sensitive flow parity'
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
[ "$(./irk запустить "$TMP/nullable-presence.irk")" = "$EXPECTED" ] || fail 'Nullable null-comparison optimization'
[ "$(./irk запустить "$TMP/nullable-presence.irk" --no-opt)" = "$EXPECTED" ] || fail 'Nullable null-comparison parity'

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
[ "$(./irk запустить "$TMP/interprocedural-chain.irk")" = "$EXPECTED" ] || fail 'Interprocedural wrapper chain'
[ "$(./irk запустить "$TMP/interprocedural-chain.irk" --no-opt)" = "$EXPECTED" ] || fail 'Interprocedural wrapper parity'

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
[ "$(./irk запустить "$TMP/nested-pure.irk")" = "$EXPECTED" ] || fail 'Nested pure interprocedural expressions'
[ "$(./irk запустить "$TMP/nested-pure.irk" --no-opt)" = "$EXPECTED" ] || fail 'Nested pure interprocedural parity'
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
[ "$(./irk запустить "$TMP/ssa-phi.irk")" = "$EXPECTED" ] || fail 'SSA phi propagation'
[ "$(./irk запустить "$TMP/ssa-phi.irk" --no-opt)" = "$EXPECTED" ] || fail 'SSA phi parity'

# SSA dominator scalability guard: hundreds of branch joins must compile
# without allocating quadratic ancestor sets; both optimizer modes agree.
{
    echo 'перем х: целое32 = 0'
    for ((idx=0; idx<180; idx++)); do
        printf 'если х == %d { х += 1 } иначе { х += 2 }\n' "$idx"
    done
    echo 'вывести(х)'
} > "$TMP/ssa-scale.irk"
[ "$(./irk запустить "$TMP/ssa-scale.irk")" = '180' ] || fail 'SSA branch scalability'
[ "$(./irk запустить "$TMP/ssa-scale.irk" --no-opt)" = '180' ] || fail 'SSA scalability parity'

echo 'Релизная проверка Иркута 1.0.0 пройдена.'
