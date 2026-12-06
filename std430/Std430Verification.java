import gpu.*;
import иркут.память.*;
import java.lang.foreign.*;
import java.lang.invoke.*;

public final class Std430Verification {
    private static int checks;
    private static void equal(long expected,long actual) {
        if(expected!=actual)throw new AssertionError("Expected "+expected+", actual "+actual);
        checks++;
    }
    private static void check(boolean value) {if(!value)throw new AssertionError("Check "+checks);checks++;}
    private static void rejects(Class<? extends Throwable> expected,Runnable action) {
        try {action.run();}catch(Throwable e){if(!expected.isInstance(e))throw new AssertionError(e);checks++;return;}
        throw new AssertionError("Expected "+expected);
    }
    public static void main(String[] args) throws Throwable {
        equal(8,Структуры.размер(Флаги.class));
        equal(12,Структуры.размер_std430(Флаги.class));
        equal(4,Структуры.выравнивание_std430(Флаги.class));
        equal(0,Структуры.смещение_std430(Флаги.class,"a"));
        equal(4,Структуры.смещение_std430(Флаги.class,"b"));
        equal(8,Структуры.смещение_std430(Флаги.class,"c"));
        equal(32,Структуры.размер(Частица.class));
        equal(40,Структуры.размер_std430(Частица.class));
        equal(8,Структуры.выравнивание_std430(Частица.class));
        equal(0,Структуры.смещение_std430(Частица.class,"active"));
        equal(4,Структуры.смещение_std430(Частица.class,"flags"));
        equal(4,Структуры.смещение_std430(Частица.class,"flags.a"));
        equal(8,Структуры.смещение_std430(Частица.class,"flags.b"));
        equal(12,Структуры.смещение_std430(Частица.class,"flags.c"));
        equal(16,Структуры.смещение_std430(Частица.class,"mass"));
        equal(24,Структуры.смещение_std430(Частица.class,"id"));
        equal(32,Структуры.смещение_std430(Частица.class,"energy"));
        var layout=Структуры.раскладка_std430(Частица.class);
        check(layout==Структуры.раскладка_std430(Частица.class));
        equal(40,MemoryLayout.sequenceLayout(2,layout).byteOffset(MemoryLayout.PathElement.sequenceElement(1)));
        equal(8,layout.byteOffset(MemoryLayout.PathElement.groupElement("flags"),MemoryLayout.PathElement.groupElement("b")));
        rejects(IllegalArgumentException.class,()->Структуры.раскладка_std430(Узкая.class));
        rejects(IllegalArgumentException.class,()->Структуры.раскладка_std430(Узкая16.class));
        rejects(IllegalArgumentException.class,()->Структуры.раскладка_std430(Символьная.class));
        rejects(IllegalArgumentException.class,()->Структуры.раскладка_std430(ВложеннаяУзкая.class));
        rejects(IllegalArgumentException.class,()->Структуры.раскладка_std430(String.class));
        var particle=new Частица(true,new Флаги(false,true,42),3.25f,1234567890123L,-2.5);
        Буфер<Частица> expired;
        try(var a=Арена.локальная();var target=Арена.локальная()) {
            var b=a.выделить_std430(Частица.class,2);expired=b;
            check(b.используется_std430());check(b.раскладка()==Раскладка.AoS);
            equal(2,b.размер());equal(80,b.размер_в_байтах());
            b.установить(0,particle);b.установить(1,particle);
            check(particle.equals(b.получить(0)));check(particle.equals(b.получить(1)));
            var raw=b.нативный_сегмент();
            equal(1,raw.get(ValueLayout.JAVA_INT,0));equal(0,raw.get(ValueLayout.JAVA_INT,4));
            equal(1,raw.get(ValueLayout.JAVA_INT,8));equal(42,raw.get(ValueLayout.JAVA_INT,12));
            equal(1234567890123L,raw.get(ValueLayout.JAVA_LONG,64));
            check(raw.get(ValueLayout.JAVA_FLOAT,56)==3.25f);check(raw.get(ValueLayout.JAVA_DOUBLE,72)==-2.5);
            raw.set(ValueLayout.JAVA_INT,4,-1);
            check(b.получить_логическое(0,"flags.a"));check(b.получить(0).getFlags().getA());
            b.установить_логическое(0,"flags.a",false);equal(0,raw.get(ValueLayout.JAVA_INT,4));
            var s=b.срез(1,1);check(s.используется_std430());equal(40,s.размер_в_байтах());
            s.установить_логическое(0,"active",false);equal(0,raw.get(ValueLayout.JAVA_INT,40));
            rejects(IndexOutOfBoundsException.class,()->s.получить_логическое(1,"active"));
            rejects(IllegalArgumentException.class,()->b.скопировать_в(target,Раскладка.SoA));
            rejects(IllegalArgumentException.class,()->a.выделить_std430(Узкая.class,1));
            var c=a.выделить_структуры(Частица.class,2,Раскладка.SoA);c.установить(0,particle);c.установить(1,particle);
            var gpu=c.скопировать_std430_в(target);check(gpu.используется_std430());check(particle.equals(gpu.получить(1)));
            var host=gpu.скопировать_C_в(target);check(!host.используется_std430());check(particle.equals(host.получить(0)));equal(64,host.размер_в_байтах());
            var duplicate=gpu.скопировать_в(a);check(duplicate.используется_std430());check(particle.equals(duplicate.получить(0)));
            var empty=a.выделить_std430(Частица.class,0);equal(0,empty.размер());equal(0,empty.скопировать_C_в(a).размер());
            if(args.length>0){
                var method=Нативные.связать(MethodHandles.lookup(),"test",MethodHandle.class,args[0],"read_flag","(Lиркут/память/Буфер;)I",0);
                try {int result=(int)method.invokeExact(gpu);throw new AssertionError("Unexpected FFI result "+result);}catch(IllegalArgumentException e){checks++;}
                int result=(int)method.invokeExact(host);equal(1,result);
                var explicit=Нативные.связать(MethodHandles.lookup(),"test",MethodHandle.class,args[0],"read_flag","(Ljava/lang/foreign/MemorySegment;)I",0);
                equal(1,(int)explicit.invokeExact(gpu.нативный_сегмент()));
            }
        }
        rejects(IllegalStateException.class,()->expired.получить_логическое(0,"active"));
        System.out.println("OK: "+checks+" std430 layout and memory checks");
    }
}
