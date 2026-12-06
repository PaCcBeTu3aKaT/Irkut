#!/usr/bin/env bash
set -euo pipefail
export LANG=C.UTF-8 LC_ALL=C.UTF-8
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
cat > "$TMP/types.irk" <<'IRK'
модуль dense
структура Point {
    x: целое32
    y: целое32
    свойство sum: целое32 пусть {
        получить { вернуть это.x + это.y }
    }
}
структура Mixed {
    tag: байт
    value: дробное64
    point: Point
    code: целое16
}
структура All {
    a: байт
    b: целое16
    c: символ
    d: целое32
    e: целое64
    f: дробное32
    g: дробное64
    h: логическое
}
IRK
./irkut build "$TMP/types.irk" --output "$TMP/types" >/dev/null
cat > "$TMP/abi.c" <<'C'
#include <stdio.h>
#include <stddef.h>
#include <stdint.h>
#include <stdbool.h>
typedef struct { int32_t x,y; } Point;
typedef struct { int8_t tag; double value; Point point; int16_t code; } Mixed;
typedef struct { int8_t a; int16_t b; uint16_t c; int32_t d; int64_t e; float f; double g; bool h; } All;
int main(void) {
    printf("%zu %zu %zu %zu %zu %zu %zu\n", sizeof(Mixed),_Alignof(Mixed),offsetof(Mixed,tag),offsetof(Mixed,value),offsetof(Mixed,point),offsetof(Mixed,code),offsetof(Mixed,point)+offsetof(Point,y));
    printf("%zu %zu %zu %zu %zu %zu %zu %zu %zu %zu\n",sizeof(All),_Alignof(All),offsetof(All,a),offsetof(All,b),offsetof(All,c),offsetof(All,d),offsetof(All,e),offsetof(All,f),offsetof(All,g),offsetof(All,h));
}
C
cc -std=c11 -Wall -Wextra -Werror "$TMP/abi.c" -o "$TMP/abi"
"$TMP/abi" > "$TMP/abi.expected"
cat > "$TMP/StructureCheck.java" <<'JAVA'
import dense.*;
import иркут.память.*;
import иркут.рантайм.IrkutMetadata;
import java.lang.foreign.MemoryLayout;
public class StructureCheck {
    static int checks;
    static void check(boolean b) { if(!b)throw new AssertionError("check "+checks); checks++; }
    static void reject(Class<? extends Throwable> expected, Runnable action) {
        try { action.run(); throw new AssertionError("expected "+expected); }
        catch(Throwable ex) { if(!expected.isInstance(ex))throw new AssertionError(ex); checks++; }
    }
    static void print(Class<?> type,String... fields) {
        System.out.print(Структуры.размер(type)+" "+Структуры.выравнивание(type));
        for(String f:fields)System.out.print(" "+Структуры.смещение(type,f));
        System.out.println();
    }
    public static void main(String[] args) {
        print(Mixed.class,"tag","value","point","code","point.y");
        print(All.class,"a","b","c","d","e","f","g","h");
        check(Mixed.class.getAnnotation(IrkutMetadata.class).layout().equals("dense:v1:32:8:tag=0,value=8,point=16,code=24"));
        check(Структуры.раскладка(Mixed.class).byteOffset(MemoryLayout.PathElement.groupElement("point"),MemoryLayout.PathElement.groupElement("y"))==20);
        check(new Point(2,3).getSum()==5);
        check(new Point(1,2).equals(new Point(1,2)));
        check(new Point(1,2).hashCode()==new Point(1,2).hashCode());
        check(!new Point(1,2).equals(new Point(2,1)));
        check(!new Point(1,2).equals(null));
        Буфер<Mixed> escaped;
        try(var a=Арена.локальная(256);var b=Арена.локальная()) {
            var buf=a.выделить_структуры(Mixed.class,3);
            escaped=buf;
            check(buf.размер()==3 && buf.размер_в_байтах()==96);
            var m=new Mixed((byte)4,1.25,new Point(5,6),(short)7);
            buf.установить(1,m);
            check(buf.получить(1).equals(m));
            check(buf.получить(1).hashCode()==m.hashCode());
            var slice=buf.срез(1,1);
            check(slice.получить(0).equals(m));
            slice.установить_целое32(0,"point.y",11);
            check(buf.получить_целое32(1,"point.y")==11);
            check(m.getPoint().getY()==6);
            var copy=slice.скопировать_в(b);
            check(copy.получить(0).equals(buf.получить(1)));
            buf.установить_дробное64(1,"value",2.5);
            check(copy.получить_дробное64(0,"value")==1.25);
            check(buf.получить_дробное64(1,"value")==2.5);
            reject(IndexOutOfBoundsException.class,()->buf.получить(3));
            reject(IndexOutOfBoundsException.class,()->buf.установить_целое32(-1,"point.y",0));
            reject(IllegalArgumentException.class,()->buf.получить_целое64(0,"point.y"));
            reject(IllegalArgumentException.class,()->buf.получить_целое32(0,"missing"));
            reject(IllegalArgumentException.class,()->buf.получить_целое32(0));
            reject(IllegalArgumentException.class,()->a.выделить_структуры(String.class,1));
            reject(NullPointerException.class,()->buf.установить(0,null));
            var all=b.выделить_структуры(All.class,1);
            var v=new All((byte)-1,(short)2,'Z',3,4L,5.25f,6.5,true);
            all.установить(0,v);check(all.получить(0).equals(v));
            check(all.получить_байт(0,"a")==-1);
            check(all.получить_целое16(0,"b")==2);
            check(all.получить_символ(0,"c")=='Z');
            check(all.получить_целое32(0,"d")==3);
            check(all.получить_целое64(0,"e")==4);
            check(all.получить_дробное32(0,"f")==5.25f);
            check(all.получить_дробное64(0,"g")==6.5);
            check(all.получить_логическое(0,"h"));
            all.установить_логическое(0,"h",false);check(!all.получить(0).getH());
            check(b.выделить_структуры(Point.class,0).размер()==0);
        }
        reject(IllegalStateException.class,()->escaped.получить(0));
        reject(IllegalStateException.class,()->escaped.получить_целое32(1,"point.y"));
        System.err.println("OK: "+checks+" structure checks");
    }
}
JAVA
javac --release 27 -encoding UTF-8 -cp "$TMP/types" -d "$TMP/types" "$TMP/StructureCheck.java"
java -Xverify:all -cp "$TMP/types" StructureCheck > "$TMP/abi.actual"
diff -u "$TMP/abi.expected" "$TMP/abi.actual"
printf 'OK: sizeof, _Alignof, offsetof against native C ABI\n'
cat > "$TMP/separate.irk" <<'IRK'
подключить dense.Point
подключить иркут.память.Арена
подключить иркут.память.Структуры
структура Wrapper {
    point: Point
    code: целое64
}
использовать (арена = Арена.локальная()) {
    пусть б = арена.выделить_структуры(Wrapper.класс, 1)
    б.установить(0, новый Wrapper(новый Point(2,3), 9))
    вывести(б.получить(0).point.sum)
    вывести(Структуры.размер(Wrapper.класс))
}
IRK
for mode in opt no-opt; do
    flags=(); [[ "$mode" != no-opt ]] || flags+=(--no-opt)
    [[ "$(./irkut run examples/block2/structure.irk --jvm-arg -Xverify:all "${flags[@]}")" == $'24\n8\n12\n3\n10\n11\n48\n2\ntrue' ]]
    [[ "$(./irkut run "$TMP/separate.irk" --classpath "$TMP/types" --jvm-arg -Xverify:all "${flags[@]}")" == $'5\n16' ]]
    printf 'OK: dense structures and separate compilation (%s)\n' "$mode"
done
for invalid in 'структура X {}' 'структура X { x: X }' 'структура X { x: строка }' 'структура X { x: целое32? }' $'структура X { x: Y }\nструктура Y { y: X }' $'класс Y {}\nструктура X { x: Y }' $'структура X { x: целое32; x: целое32 }' $'структура X { x: целое32 }\nпусть x = новый X(1)\nx.x = 2' $'структура X { x: целое32; свойство y: целое32 перем = 1 }'; do
    printf '%s\n' "$invalid" > "$TMP/invalid.irk"
    if ./irkut check "$TMP/invalid.irk" > "$TMP/error" 2>&1; then
        printf 'FAIL: %s\n' "$invalid" >&2; exit 1
    fi
done
printf 'OK: 9 negative structure checks\n'
