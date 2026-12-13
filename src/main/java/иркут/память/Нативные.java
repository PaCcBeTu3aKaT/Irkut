package иркут.память;

import java.lang.foreign.*;
import java.lang.invoke.*;
import java.nio.file.Path;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.*;
import иркут.рантайм.IrkutMetadata;

public final class Нативные {
    private static final Linker LINKER=Linker.nativeLinker();
    private static final MethodHandles.Lookup LOOKUP=MethodHandles.lookup();
    private static final ConcurrentHashMap<String,SymbolLookup> LIBRARIES=new ConcurrentHashMap<>();
    private Нативные() {}

    private static SymbolLookup library(String name) {
        if(name.equals("c"))return LINKER.defaultLookup();
        return LIBRARIES.computeIfAbsent(name,n->{
            if(n.equals("m") && System.getProperty("os.name").equals("Linux"))return SymbolLookup.libraryLookup("libm.so.6",Arena.global());
            if(n.contains("/") || n.contains("\\"))return SymbolLookup.libraryLookup(Path.of(n).toAbsolutePath().normalize(),Arena.global());
            try{return SymbolLookup.libraryLookup(n,Arena.global());}
            catch(IllegalArgumentException ex){return SymbolLookup.libraryLookup(System.mapLibraryName(n),Arena.global());}
        });
    }
    static MemoryLayout layout(Class<?> type) {
        if(type==byte.class)return ValueLayout.JAVA_BYTE;
        if(type==short.class)return ValueLayout.JAVA_SHORT;
        if(type==char.class)return ValueLayout.JAVA_CHAR;
        if(type==boolean.class)return ValueLayout.JAVA_BOOLEAN;
        if(type==int.class)return ValueLayout.JAVA_INT;
        if(type==long.class)return ValueLayout.JAVA_LONG;
        if(type==float.class)return ValueLayout.JAVA_FLOAT;
        if(type==double.class)return ValueLayout.JAVA_DOUBLE;
        if(type==MemorySegment.class || type==Буфер.class || type==Срез.class || type==Колбэк.class || type==АсинхронныйКолбэк.class || type.isArray())return ValueLayout.ADDRESS;
        if(dense(type))return Структуры.раскладка(type);
        throw new IllegalArgumentException("Неподдерживаемый тип FFI: "+type.getTypeName());
    }
    public static MethodHandle связать(MethodHandles.Lookup caller,String ignored,Class<?> constantType,String library,String symbol,String descriptor,int flags) throws ReflectiveOperationException {
        if(constantType!=MethodHandle.class || flags<0)throw new IllegalArgumentException("Некорректный контракт FFI");
        int pointerSource=(flags>>>2)-1;
        boolean critical=(flags&1)!=0;
        MethodType type=MethodType.fromMethodDescriptorString(descriptor,caller.lookupClass().getClassLoader());
        boolean aggregate=dense(type.returnType())||type.parameterList().stream().anyMatch(Нативные::dense);
        boolean global=(flags&2)!=0;
        if((global&&pointerSource>=0)||((global||pointerSource>=0)!=(type.returnType()==MemorySegment.class))||pointerSource>=type.parameterCount()||(pointerSource>=0&&critical))
            throw new IllegalArgumentException("Некорректный контракт времени жизни указателя");
        if(pointerSource>=0&&!java.util.Set.of(MemorySegment.class,Буфер.class,Срез.class).contains(type.parameterType(pointerSource)))
            throw new IllegalArgumentException("Источник указателя должен быть непрерывным сегментом");
        if(aggregate&&critical)throw new IllegalArgumentException("Структуры по значению не поддерживают critical");
        if(!type.returnType().isPrimitive()&&type.returnType()!=MemorySegment.class&&!dense(type.returnType()))
            throw new IllegalArgumentException("Недопустимый возвращаемый тип FFI");
        for(Class<?> param:type.parameterArray()){
            if(param==Колбэк.class||param==АсинхронныйКолбэк.class){
                if(critical)throw new IllegalArgumentException("Критический FFI не поддерживает колбэки");
            }else if(param.isArray()){
                if(!critical||!param.getComponentType().isPrimitive()||param.getComponentType()==boolean.class)
                    throw new IllegalArgumentException("FFI-массив должен быть одномерным примитивным массивом без boolean и требует critical");
            }
        }
        MemoryLayout[] args=new MemoryLayout[type.parameterCount()];
        for(int i=0;i<args.length;i++)args[i]=layout(type.parameterType(i));
        FunctionDescriptor signature=type.returnType()==void.class?FunctionDescriptor.ofVoid(args):FunctionDescriptor.of(layout(type.returnType()),args);
        MemorySegment address=library(library).find(symbol).orElseThrow(()->new UnsatisfiedLinkError("Не найден нативный символ "+symbol+" в "+library));
        MethodHandle handle=LINKER.downcallHandle(address,signature,critical?new Linker.Option[]{Linker.Option.critical(true)}:new Linker.Option[0]);
        if(aggregate||pointerSource>=0) {
            var wrapper=LOOKUP.findStatic(Нативные.class,"aggregateCall",MethodType.methodType(Object.class,MethodHandle.class,MethodType.class,int.class,Object[].class));
            return MethodHandles.insertArguments(wrapper,0,handle,type,pointerSource).asCollector(Object[].class,type.parameterCount()).asType(type);
        }
        for(int i=0;i<args.length;i++) {
            Class<?> param=type.parameterType(i);
            MethodHandle filter=null;
            if(param==Буфер.class || param==Срез.class)filter=LOOKUP.findVirtual(Срез.class,"сегмент_C",MethodType.methodType(MemorySegment.class)).asType(MethodType.methodType(MemorySegment.class,param));
            else if(param==Колбэк.class || param==АсинхронныйКолбэк.class) {
                if(critical)throw new IllegalArgumentException("Критический FFI не поддерживает колбэки");
                filter=LOOKUP.findVirtual(param,"адрес",MethodType.methodType(MemorySegment.class));
            } else if(param.isArray()) {
                if(!critical)throw new IllegalArgumentException("Массив JVM требует critical");
                filter=LOOKUP.findStatic(MemorySegment.class,"ofArray",MethodType.methodType(MemorySegment.class,param));
            }
            if(filter!=null)handle=MethodHandles.filterArguments(handle,i,filter);
        }
        if(!handle.type().equals(type))throw new IllegalArgumentException("Несовместимая сигнатура FFI: "+type+" / "+handle.type());
        return handle;
    }

    private static boolean dense(Class<?> type) {
        var meta=type.getAnnotation(IrkutMetadata.class);
        return meta!=null&&meta.layout().startsWith("dense:v1:");
    }

    private static Object aggregateCall(MethodHandle handle,MethodType type,int pointerSource,Object[] values) throws Throwable {
        try(var arena=Arena.ofConfined()) {
            boolean resultDense=dense(type.returnType());
            Object[] args=new Object[values.length+(resultDense?1:0)];
            int start=resultDense?1:0;
            if(resultDense)args[0]=arena;
            for(int i=0;i<values.length;i++) {
                Class<?> p=type.parameterType(i);
                Object v=values[i];
                if(dense(p)) {
                    var d=Структуры.описание(p);
                    var segment=arena.allocate(d.layout);
                    d.write(segment,0,v);
                    v=segment;
                } else if(v instanceof Срез<?> slice)v=slice.сегмент_C();
                else if(v instanceof Колбэк callback)v=callback.адрес();
                else if(v instanceof АсинхронныйКолбэк callback)v=callback.адрес();
                args[i+start]=v;
            }
            Object result=handle.invokeWithArguments(args);
            if(pointerSource>=0){
                var source=(MemorySegment)args[pointerSource+start];
                var returned=(MemorySegment)result;
                if(returned.address()==0)return MemorySegment.NULL;
                long offset=Math.subtractExact(returned.address(),source.address());
                if(offset<0||offset>source.byteSize())throw new IllegalStateException("Нативный результат находится вне заимствованного сегмента");
                return source.asSlice(offset);
            }
            return resultDense?Структуры.описание(type.returnType()).read((MemorySegment)result,0):result;
        }
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull,nonnull")
    public static Колбэк колбэк_целое32(Арена arena,IntUnaryOperator callback) {
        return Колбэк.создать(arena,callback,IntUnaryOperator.class,"applyAsInt",MethodType.methodType(int.class,int.class));
    }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull,nonnull")
    public static Колбэк колбэк_два_целое32(Арена arena,IntBinaryOperator callback) {
        return Колбэк.создать(arena,callback,IntBinaryOperator.class,"applyAsInt",MethodType.methodType(int.class,int.class,int.class));
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull,nonnull")
    public static Колбэк колбэк_целое64(Арена arena,LongUnaryOperator callback) {
        return Колбэк.создать(arena,callback,LongUnaryOperator.class,"applyAsLong",MethodType.methodType(long.class,long.class));
    }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull,nonnull")
    public static Колбэк колбэк_два_целое64(Арена arena,LongBinaryOperator callback) {
        return Колбэк.создать(arena,callback,LongBinaryOperator.class,"applyAsLong",MethodType.methodType(long.class,long.class,long.class));
    }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull,nonnull")
    public static Колбэк колбэк_дробное64(Арена arena,DoubleUnaryOperator callback) {
        return Колбэк.создать(arena,callback,DoubleUnaryOperator.class,"applyAsDouble",MethodType.methodType(double.class,double.class));
    }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull,nonnull")
    public static Колбэк колбэк_два_дробное64(Арена arena,DoubleBinaryOperator callback) {
        return Колбэк.создать(arena,callback,DoubleBinaryOperator.class,"applyAsDouble",MethodType.methodType(double.class,double.class,double.class));
    }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull,nonnull")
    public static Колбэк колбэк_действие(Арена arena,Runnable callback) {
        return Колбэк.создать(arena,callback,Runnable.class,"run",MethodType.methodType(void.class));
    }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull,nonnull")
    public static Колбэк колбэк(Арена arena,MethodHandle callback) {
        return Колбэк.создать(arena,callback);
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static АсинхронныйКолбэк асинхронный_колбэк_целое32(IntUnaryOperator callback) {
        return АсинхронныйКолбэк.создать(callback,IntUnaryOperator.class,"applyAsInt",MethodType.methodType(int.class,int.class));
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static АсинхронныйКолбэк асинхронный_колбэк_два_целое32(IntBinaryOperator callback) {
        return АсинхронныйКолбэк.создать(callback,IntBinaryOperator.class,"applyAsInt",MethodType.methodType(int.class,int.class,int.class));
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static АсинхронныйКолбэк асинхронный_колбэк_целое64(LongUnaryOperator callback) {
        return АсинхронныйКолбэк.создать(callback,LongUnaryOperator.class,"applyAsLong",MethodType.methodType(long.class,long.class));
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static АсинхронныйКолбэк асинхронный_колбэк_два_целое64(LongBinaryOperator callback) {
        return АсинхронныйКолбэк.создать(callback,LongBinaryOperator.class,"applyAsLong",MethodType.methodType(long.class,long.class,long.class));
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static АсинхронныйКолбэк асинхронный_колбэк_дробное64(DoubleUnaryOperator callback) {
        return АсинхронныйКолбэк.создать(callback,DoubleUnaryOperator.class,"applyAsDouble",MethodType.methodType(double.class,double.class));
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static АсинхронныйКолбэк асинхронный_колбэк_два_дробное64(DoubleBinaryOperator callback) {
        return АсинхронныйКолбэк.создать(callback,DoubleBinaryOperator.class,"applyAsDouble",MethodType.methodType(double.class,double.class,double.class));
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static АсинхронныйКолбэк асинхронный_колбэк_действие(Runnable callback) {
        return АсинхронныйКолбэк.создать(callback,Runnable.class,"run",MethodType.methodType(void.class));
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static АсинхронныйКолбэк асинхронный_колбэк(MethodHandle callback) {
        return АсинхронныйКолбэк.создать(callback);
    }
}
