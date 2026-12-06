import gpuvec.*;
import иркут.математика.*;
import иркут.память.*;
import java.lang.foreign.*;
import java.util.*;

public final class LayoutVerification {
    private static int checks;
    static void check(boolean b){if(!b)throw new AssertionError("check "+checks);checks++;}
    static void equal(long a,long b){if(a!=b)throw new AssertionError(a+" != "+b);checks++;}
    static void equal(float a,float b){check(Float.compare(a,b)==0);}
    static void rejects(Class<? extends Throwable> expected,Runnable r){try{r.run();}catch(Throwable t){if(expected.isInstance(t)){checks++;return;}throw new AssertionError(t);}throw new AssertionError("expected "+expected);}
    static void layout(Class<?> type,long size,long align,long stride){equal(size,Структуры.размер_std430(type));equal(align,Структуры.выравнивание_std430(type));equal(stride,Структуры.шаг_std430(type));equal(stride*2,Структуры.раскладка_массива_std430(type,2).byteSize());}
    public static void main(String[] args) {
        layout(Вектор2.class,8,8,8);layout(Вектор3.class,12,16,16);layout(Вектор4.class,16,16,16);
        layout(Матрица2.class,16,8,16);layout(Матрица3.class,48,16,48);layout(Матрица4.class,64,16,64);
        layout(Ряд.class,32,16,32);layout(Сетка.class,64,16,64);layout(Матрицы.class,96,16,96);
        layout(Запись.class,352,16,352);
        equal(12,Структуры.размер(Вектор3.class));equal(36,Структуры.размер(Матрица3.class));
        equal(16,Структуры.смещение_std430(Матрица3.class,"c1"));equal(32,Структуры.смещение_std430(Матрица3.class,"c2"));
        equal(28,Структуры.смещение_std430(Запись.class,"weight"));
        var v=new Вектор3(1,2,3);var w=new Вектор3(4,5,6);
        check(v.сложить(w).equals(new Вектор3(5,7,9)));check(v.вычесть(w).equals(new Вектор3(-3,-3,-3)));equal(32f,v.скалярное(w));check(v.векторное(w).equals(new Вектор3(-3,6,-3)));
        check(new Вектор2(0,0).нормализовать().equals(new Вектор2(0,0)));equal(5f,new Вектор2(3,4).длина());check(Math.abs(new Вектор4(1,2,3,4).нормализовать().длина()-1f)<1e-6f);
        var m=new Матрица3(v,w,new Вектор3(7,8,9));
        check(m.преобразовать(new Вектор3(1,0,0)).equals(v));check(m.умножить(Матрица3.единичная()).equals(m));check(m.транспонировать().транспонировать().equals(m));
        check(Матрица2.единичная().преобразовать(new Вектор2(2,3)).equals(new Вектор2(2,3)));check(Матрица4.единичная().преобразовать(new Вектор4(2,3,4,5)).equals(new Вектор4(2,3,4,5)));
        var row=new Ряд(v,w);var grid=new Сетка(row,row);var record=new Запись(1,new Вектор2(2,3),v,4,new Вектор4(4,5,6,7),Матрица2.единичная(),m,Матрица4.единичная(),grid,new Матрицы(m,m),true);
        Буфер<Вектор3> expired;
        try(var a=Арена.локальная();var target=Арена.локальная()) {
            var vectors=a.выделить_std430(Вектор3.class,2);expired=vectors;vectors.установить(0,v);vectors.установить(1,w);
            equal(32,vectors.размер_в_байтах());equal(2,vectors.размер());equal(6f,vectors.нативный_сегмент().get(ValueLayout.JAVA_FLOAT,24));equal(0f,vectors.нативный_сегмент().get(ValueLayout.JAVA_FLOAT,12));
            check(vectors.срез(1,1).получить(0).equals(w));check(vectors.скопировать_C_в(target).получить(1).equals(w));check(vectors.скопировать_C_в(target).скопировать_std430_в(a).получить(1).equals(w));
            equal(0,a.выделить_std430(Вектор3.class,0).размер_в_байтах());rejects(IndexOutOfBoundsException.class,()->vectors.получить(2));
            var host=a.выделить_структуры(Запись.class,2,Раскладка.SoA);host.установить(0,record);host.установить(1,record);
            var gpu=host.скопировать_std430_в(target);check(gpu.получить(1).equals(record));check(gpu.скопировать_C_в(a).получить(1).equals(record));
            equal(352*2,gpu.размер_в_байтах());
            var raw=gpu.нативный_сегмент();
            equal(4f,raw.get(ValueLayout.JAVA_FLOAT,28));
            for(String field:List.of("m3.c2.z","grid.b.b.z","matrices.b.c1.y")) {gpu.установить_дробное32(1,field,42);equal(42f,raw.get(ValueLayout.JAVA_FLOAT,352+Структуры.смещение_std430(Запись.class,field)));equal(42f,gpu.скопировать_C_в(a).получить_дробное32(1,field));}
            check(gpu.скопировать_в(a).используется_std430());rejects(IllegalArgumentException.class,()->gpu.скопировать_в(a,Раскладка.SoA));
        }
        rejects(IllegalStateException.class,()->expired.получить_дробное32(0,"x"));
        try(var bump=Арена.локальная(16)){equal(16,bump.выделить_std430(Вектор3.class,1).размер_в_байтах());}
        var fields=List.of("prefix","v2","v3","weight","v4","m2","m3","m4","grid","matrices","enabled");
        for(String f:fields)System.out.println("offset "+f+" "+Структуры.смещение_std430(Запись.class,f));
        System.out.println("stride Record "+Структуры.шаг_std430(Запись.class));
        System.out.println("stride vec3 "+Структуры.шаг_std430(Вектор3.class));
        System.out.println("stride mat3 "+Структуры.шаг_std430(Матрица3.class));
        System.out.println("stride row "+Структуры.шаг_std430(Ряд.class));
        System.out.println("matrix m2 "+Структуры.смещение_std430(Матрица2.class,"c1"));
        System.out.println("matrix m3 "+Структуры.смещение_std430(Матрица3.class,"c1"));
        System.out.println("matrix m4 "+Структуры.смещение_std430(Матрица4.class,"c1"));
        System.out.println("matrix matrices "+Структуры.смещение_std430(Матрица3.class,"c1"));
        for(String f:fields)System.out.println("C-offset "+f+" "+Структуры.смещение(Запись.class,f));
        var hostTypes=Map.of("Record",Запись.class,"vec2",Вектор2.class,"vec3",Вектор3.class,"vec4",Вектор4.class,"mat2",Матрица2.class,"mat3",Матрица3.class,"mat4",Матрица4.class);
        for(var e:hostTypes.entrySet()) {System.out.println("C-size "+e.getKey()+" "+Структуры.размер(e.getValue()));System.out.println("C-align "+e.getKey()+" "+Структуры.выравнивание(e.getValue()));}
        System.out.println("OK: "+checks+" GPU layout, mathematics, lifetime and conversion checks");
    }
}
