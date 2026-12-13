package иркут.память;

import java.lang.foreign.*;
import java.lang.invoke.*;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

public final class Колбэк {
    private static final MethodHandles.Lookup LOOKUP=MethodHandles.lookup();
    private final MemorySegment address;
    private final AtomicReference<Throwable> failure;
    private Колбэк(MemorySegment address,AtomicReference<Throwable> failure) {this.address=address;this.failure=failure;}

    static Колбэк создать(Арена arena,MethodHandle fn) {
        Objects.requireNonNull(arena);
        return создать(arena.ffmArena(),fn);
    }

    static Колбэк создать(Arena arena,MethodHandle fn) {
        Objects.requireNonNull(arena);Objects.requireNonNull(fn);
        var type=fn.type();
        Class<?> result=type.returnType();
        if(!result.isPrimitive())throw new IllegalArgumentException("Колбэк должен возвращать примитив или ничего");
        MemoryLayout[] args=new MemoryLayout[type.parameterCount()];
        for(int i=0;i<args.length;i++){
            Class<?> param=type.parameterType(i);
            if(!param.isPrimitive()&&param!=MemorySegment.class)throw new IllegalArgumentException("Недопустимый параметр колбэка: "+param);
            args[i]=Нативные.layout(param);
        }
        var signature=result==void.class?FunctionDescriptor.ofVoid(args):FunctionDescriptor.of(Нативные.layout(result),args);
        var failure=new AtomicReference<Throwable>();
        try {
            var record=LOOKUP.findStatic(Колбэк.class,"recordFailure",MethodType.methodType(void.class,AtomicReference.class,Throwable.class)).bindTo(failure);
            var fallback=MethodHandles.dropArguments(MethodHandles.zero(result),0,Throwable.class);
            var handler=MethodHandles.foldArguments(fallback,record);
            var guarded=MethodHandles.catchException(fn,Throwable.class,handler);
            return new Колбэк(Linker.nativeLinker().upcallStub(guarded,signature,arena),failure);
        }catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
    }
    private static void recordFailure(AtomicReference<Throwable> failure,Throwable error){failure.compareAndSet(null,error);}
    static Колбэк создать(Арена arena,Object fn,Class<?> sam,String method,MethodType type) {
        try{return создать(arena,LOOKUP.findVirtual(sam,method,type).bindTo(Objects.requireNonNull(fn)));}
        catch(ReflectiveOperationException ex){throw new IllegalStateException(ex);}
    }
    MemorySegment адрес(){return address;}
    public void проверить(){Throwable e=failure.getAndSet(null);if(e!=null)throw new IllegalStateException("Исключение в нативном колбэке",e);}
}
