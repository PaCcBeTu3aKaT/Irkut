package иркут.память;

import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.invoke.VarHandle;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import иркут.рантайм.IrkutMetadata;

public final class Структуры {
    private Структуры() {}

    private static final ClassValue<Описание> CACHE = new ClassValue<>() {
        @Override protected Описание computeValue(Class<?> type) { return построить(type,false); }
    };

    private static final ClassValue<Описание> GPU_CACHE = new ClassValue<>() {
        @Override protected Описание computeValue(Class<?> type) { описание(type); return построить(type,true); }
    };

    static Описание описание(Class<?> type) { return CACHE.get(type); }
    static Описание описание_std430(Class<?> type) { return GPU_CACHE.get(type); }

    public static long размер_std430(Class<?> type) { return описание_std430(type).layout.byteSize(); }
    public static long шаг_std430(Class<?> type) { return описание_std430(type).stride(); }
    public static long выравнивание_std430(Class<?> type) { return описание_std430(type).layout.byteAlignment(); }
    public static long смещение_std430(Class<?> type,String field) { return описание_std430(type).поле(field).offset; }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull")
    public static MemoryLayout раскладка_std430(Class<?> type) { return описание_std430(type).layout; }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull,nonnull")
    public static MemoryLayout раскладка_массива_std430(Class<?> type,long count) {
        var description=описание_std430(type);
        var layout=description.layout;
        long padding=description.stride()-layout.byteSize();
        if(padding!=0)layout=MemoryLayout.structLayout(layout,MemoryLayout.paddingLayout(padding));
        return MemoryLayout.sequenceLayout(count,layout);
    }

    public static long размер(Class<?> type) { return описание(type).layout.byteSize(); }
    public static long выравнивание(Class<?> type) { return описание(type).layout.byteAlignment(); }
    public static long смещение(Class<?> type, String field) { return описание(type).поле(field).offset; }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull;params=nonnull")
    public static MemoryLayout раскладка(Class<?> type) { return описание(type).layout; }

    record Поле(long offset, MemoryLayout layout, Class<?> type, MethodHandle getter, Описание nested, VarHandle handle) {}

    static final class Описание {
        final Class<?> type;
        final boolean std430;
        final MemoryLayout layout;
        final List<Поле> fields;
        final Map<String,Поле> paths;
        final MethodHandle constructor;

        Описание(Class<?> type, boolean std430, MemoryLayout layout, List<Поле> fields, Map<String,Поле> paths, MethodHandle constructor) {
            this.type=type; this.std430=std430; this.layout=layout; this.fields=List.copyOf(fields); this.paths=Map.copyOf(paths); this.constructor=constructor;
        }

        long stride() { return Math.addExact(layout.byteSize(),layout.byteAlignment()-1)&-layout.byteAlignment(); }

        Поле поле(String path) {
            Поле result=paths.get(path);
            if(result==null) throw new IllegalArgumentException("Неизвестное поле структуры: "+path);
            return result;
        }

        Object read(MemorySegment segment,long base) {
            Object[] args=new Object[fields.size()];
            for(int i=0;i<args.length;i++) {
                Поле f=fields.get(i);
                long off=base+f.offset;
                args[i]=f.nested!=null ? f.nested.read(segment,off) : readPrimitive(segment,off,f);
            }
            try { return constructor.invokeExact(args); }
            catch(Throwable t) { throw unchecked(t); }
        }

        Object readColumns(Срез.Колонки columns,long index,long base) {
            Object[] args=new Object[fields.size()];
            for(int i=0;i<args.length;i++) {
                var f=fields.get(i); long off=base+f.offset;
                args[i]=f.nested!=null?f.nested.readColumns(columns,index,off):readPrimitive(columns.segments.get(off),Math.multiplyExact(index,f.layout.byteSize()),f);
            }
            try {return constructor.invokeExact(args);} catch(Throwable t) {throw unchecked(t);}
        }

        void writeColumns(Срез.Колонки columns,long index,long base,Object value) {
            Objects.requireNonNull(value);
            if(value.getClass()!=type) throw new IllegalArgumentException("Несовместимый тип структуры");
            for(var f:fields) {
                Object v;
                try {v=f.getter.invokeExact(value);} catch(Throwable t) {throw unchecked(t);}
                long off=base+f.offset;
                if(f.nested!=null) f.nested.writeColumns(columns,index,off,v);
                else writePrimitive(columns.segments.get(off),Math.multiplyExact(index,f.layout.byteSize()),f,v);
            }
        }

        void write(MemorySegment segment,long base,Object value) {
            Objects.requireNonNull(value,"Структура не может быть пустой");
            if(value.getClass()!=type) throw new IllegalArgumentException("Несовместимый тип структуры: "+value.getClass().getName());
            for(Поле f:fields) {
                Object v;
                try { v=f.getter.invokeExact(value); }
                catch(Throwable t) { throw unchecked(t); }
                long off=base+f.offset;
                if(f.nested!=null) f.nested.write(segment,off,v);
                else writePrimitive(segment,off,f,v);
            }
        }
    }

    private static RuntimeException unchecked(Throwable t) {
        if(t instanceof RuntimeException r) return r;
        if(t instanceof Error e) throw e;
        return new IllegalStateException("Ошибка доступа к структуре",t);
    }

    private static Описание построить(Class<?> type,boolean std430) {
        IrkutMetadata meta=type.getAnnotation(IrkutMetadata.class);
        if(meta==null || !meta.layout().startsWith("dense:v1:") || !Modifier.isFinal(type.getModifiers()))
            throw new IllegalArgumentException("Тип не является плотной структурой Иркута: "+type.getName());
        String[] parts=meta.layout().split(":",5);
        long declaredSize=Long.parseLong(parts[2]), declaredAlign=Long.parseLong(parts[3]);
        List<MemoryLayout> members=new ArrayList<>();
        List<Поле> fields=new ArrayList<>();
        List<Class<?>> types=new ArrayList<>();
        Map<String,Поле> paths=new LinkedHashMap<>();
        long offset=0, align=1;
        int vectorWidth=std430?vectorWidth(type):0;
        boolean array=type.isAnnotationPresent(ФиксированныйМассив.class);
        boolean matrix=std430 && (type==иркут.математика.Матрица2.class || type==иркут.математика.Матрица3.class || type==иркут.математика.Матрица4.class);
        Class<?> elementType=null;
        try {
            var lookup=MethodHandles.publicLookup();
            for(String item:parts[4].split(",")) {
                String[] pair=item.split("=",2);
                String name=pair[0];
                String getter="get"+new String(Character.toChars(Character.toUpperCase(name.codePointAt(0))))+name.substring(Character.charCount(name.codePointAt(0)));
                var method=type.getMethod(getter);
                Class<?> fieldType=method.getReturnType();
                if(array || matrix) {
                    if(elementType==null)elementType=fieldType;
                    else if(elementType!=fieldType)throw new IllegalArgumentException("Фиксированный массив требует одинаковые типы элементов: "+type.getName());
                }
                var field=type.getDeclaredField("$irk$prop$"+name);
                if(field.getType()!=fieldType || !Modifier.isFinal(field.getModifiers()) || Modifier.isStatic(field.getModifiers()))
                    throw new IllegalArgumentException("Некорректное поле плотной структуры: "+name);
                Описание nested=fieldType.isPrimitive()?null:(std430?описание_std430(fieldType):описание(fieldType));
                MemoryLayout member=fieldType.isPrimitive()?primitive(fieldType,std430):nested.layout;
                long fieldAlign=member.byteAlignment();
                long aligned=Math.addExact(offset,fieldAlign-1)&-fieldAlign;
                if(!std430 && aligned!=Long.parseLong(pair[1])) throw new IllegalArgumentException("Несовпадение смещения поля: "+name);
                if(aligned>offset) members.add(MemoryLayout.paddingLayout(aligned-offset));
                members.add(member.withName(name));
                MethodHandle handle=lookup.unreflect(method).asType(MethodType.methodType(Object.class,Object.class));
                Поле f=new Поле(aligned,member,fieldType,handle,nested,fieldType.isPrimitive()?member.varHandle():null);
                if(paths.putIfAbsent(name,f)!=null) throw new IllegalArgumentException("Повторное поле: "+name);
                if(nested!=null) for(var entry:nested.paths.entrySet()) {
                    var n=entry.getValue();
                    paths.put(name+"."+entry.getKey(),new Поле(Math.addExact(aligned,n.offset),n.layout,n.type,n.getter,n.nested,n.handle));
                }
                fields.add(f); types.add(fieldType);
                offset=Math.addExact(aligned,member.byteSize()); align=Math.max(align,fieldAlign);
                if(array || matrix) {
                    long padded=Math.addExact(offset,fieldAlign-1)&-fieldAlign;
                    if(padded>offset)members.add(MemoryLayout.paddingLayout(padded-offset));
                    offset=padded;
                }
            }
            if(vectorWidth!=0)align=vectorWidth==2?8:16;
            long size=vectorWidth!=0?offset:Math.addExact(offset,align-1)&-align;
            if(!std430 && (size!=declaredSize || align!=declaredAlign)) throw new IllegalArgumentException("Несовпадение раскладки структуры: "+type.getName());
            if(size>offset) members.add(MemoryLayout.paddingLayout(size-offset));
            MemoryLayout layout=MemoryLayout.structLayout(members.toArray(MemoryLayout[]::new)).withByteAlignment(align);
            if(layout.byteSize()!=size || layout.byteAlignment()!=align) throw new IllegalArgumentException("Некорректная FFM-раскладка структуры");
            MethodHandle constructor=lookup.findConstructor(type,MethodType.methodType(void.class,types)).asSpreader(Object[].class,types.size()).asType(MethodType.methodType(Object.class,Object[].class));
            return new Описание(type,std430,layout,fields,paths,constructor);
        } catch(ReflectiveOperationException e) { throw new IllegalArgumentException("Некорректный JVM-контракт структуры: "+type.getName(),e); }
    }

    private static int vectorWidth(Class<?> type) {
        if(type==иркут.математика.Вектор2.class)return 2;
        if(type==иркут.математика.Вектор3.class)return 3;
        if(type==иркут.математика.Вектор4.class)return 4;
        return 0;
    }

    private static ValueLayout primitive(Class<?> t,boolean std430) {
        if(std430) {
            if(t==boolean.class) return ValueLayout.JAVA_INT;
            if(t==byte.class || t==short.class || t==char.class)
                throw new IllegalArgumentException("std430 без расширений не поддерживает 8/16-битное поле: "+t.getName());
        }
        if(t==byte.class) return ValueLayout.JAVA_BYTE;
        if(t==boolean.class) return ValueLayout.JAVA_BOOLEAN;
        if(t==short.class) return ValueLayout.JAVA_SHORT;
        if(t==char.class) return ValueLayout.JAVA_CHAR;
        if(t==int.class) return ValueLayout.JAVA_INT;
        if(t==long.class) return ValueLayout.JAVA_LONG;
        if(t==float.class) return ValueLayout.JAVA_FLOAT;
        if(t==double.class) return ValueLayout.JAVA_DOUBLE;
        throw new IllegalArgumentException("Неподдерживаемый тип поля: "+t.getName());
    }

    private static Object readPrimitive(MemorySegment s,long off,Поле f) {
        Class<?> t=f.type;
        if(t==boolean.class && f.layout.byteSize()==4) return s.get(ValueLayout.JAVA_INT,off)!=0;
        if(t==byte.class) return s.get(ValueLayout.JAVA_BYTE,off);
        if(t==boolean.class) return s.get(ValueLayout.JAVA_BOOLEAN,off);
        if(t==short.class) return s.get(ValueLayout.JAVA_SHORT,off);
        if(t==char.class) return s.get(ValueLayout.JAVA_CHAR,off);
        if(t==int.class) return s.get(ValueLayout.JAVA_INT,off);
        if(t==long.class) return s.get(ValueLayout.JAVA_LONG,off);
        if(t==float.class) return s.get(ValueLayout.JAVA_FLOAT,off);
        if(t==double.class) return s.get(ValueLayout.JAVA_DOUBLE,off);
        throw new IllegalArgumentException("Неподдерживаемый тип поля");
    }

    private static void writePrimitive(MemorySegment s,long off,Поле f,Object v) {
        Class<?> t=f.type;
        if(t==boolean.class && f.layout.byteSize()==4) { s.set(ValueLayout.JAVA_INT,off,(Boolean)v?1:0); return; }
        if(t==byte.class) s.set(ValueLayout.JAVA_BYTE,off,(Byte)v);
        else if(t==boolean.class) s.set(ValueLayout.JAVA_BOOLEAN,off,(Boolean)v);
        else if(t==short.class) s.set(ValueLayout.JAVA_SHORT,off,(Short)v);
        else if(t==char.class) s.set(ValueLayout.JAVA_CHAR,off,(Character)v);
        else if(t==int.class) s.set(ValueLayout.JAVA_INT,off,(Integer)v);
        else if(t==long.class) s.set(ValueLayout.JAVA_LONG,off,(Long)v);
        else if(t==float.class) s.set(ValueLayout.JAVA_FLOAT,off,(Float)v);
        else if(t==double.class) s.set(ValueLayout.JAVA_DOUBLE,off,(Double)v);
        else throw new IllegalArgumentException("Неподдерживаемый тип поля");
    }
}
