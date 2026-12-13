package иркут.память;

import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.util.Objects;
import иркут.рантайм.IrkutMetadata;

public sealed class Срез<T> implements Iterable<T> permits Буфер {
    enum Вид {
        ЦЕЛОЕ32(ValueLayout.JAVA_INT), ЦЕЛОЕ64(ValueLayout.JAVA_LONG),
        ДРОБНОЕ32(ValueLayout.JAVA_FLOAT), ДРОБНОЕ64(ValueLayout.JAVA_DOUBLE),
        БАЙТ(ValueLayout.JAVA_BYTE), ЦЕЛОЕ16(ValueLayout.JAVA_SHORT),
        СИМВОЛ(ValueLayout.JAVA_CHAR), ЛОГИЧЕСКОЕ(ValueLayout.JAVA_BOOLEAN);
        final ValueLayout layout;
        Вид(ValueLayout layout) { this.layout = layout; }
    }

    final MemorySegment segment;
    final Вид вид;
    final Структуры.Описание dense;
    final Колонки columns;

    static final class Колонки {
        final java.util.Map<Long, MemorySegment> segments;
        final java.util.Map<Long, Структуры.Поле> fields;
        final java.util.IdentityHashMap<Структуры.Поле,MemorySegment> direct;
        final long count;
        final long payloadBytes;
        Колонки(Арена arena, long count, Структуры.Описание dense) {
            if(count<0) throw new IllegalArgumentException("Отрицательный размер буфера");
            this.count=count;
            var leaves=new java.util.TreeMap<Long,Структуры.Поле>();
            for(var f:dense.paths.values()) if(f.nested()==null) leaves.put(f.offset(),f);
            fields=java.util.Map.copyOf(leaves);
            var data=new java.util.LinkedHashMap<Long,MemorySegment>();
            var offsets=new java.util.LinkedHashMap<Long,Long>();
            long allocation=0, payload=0, alignment=1;
            for(var entry:leaves.entrySet()) {
                var layout=entry.getValue().layout();
                long a=layout.byteAlignment(), bytes=Math.multiplyExact(count,layout.byteSize());
                allocation=Math.addExact(allocation,a-1)&-a;
                offsets.put(entry.getKey(),allocation);
                allocation=Math.addExact(allocation,bytes); payload=Math.addExact(payload,bytes); alignment=Math.max(alignment,a);
            }
            var block=arena.выделить_байты(allocation,alignment);
            direct=new java.util.IdentityHashMap<>();
            for(var entry:leaves.entrySet()) {
                var f=entry.getValue();
                var col=block.asSlice(offsets.get(entry.getKey()),Math.multiplyExact(count,f.layout().byteSize()));
                data.put(entry.getKey(),col);direct.put(f,col);
            }
            segments=java.util.Map.copyOf(data); payloadBytes=payload;
        }
        private Колонки(Колонки original,long start,long count) {
            this.count=count; fields=original.fields;
            var data=new java.util.LinkedHashMap<Long,MemorySegment>(); direct=new java.util.IdentityHashMap<>();
            long payload=0;
            for(var entry:fields.entrySet()) {
                long size=entry.getValue().layout().byteSize(), bytes=Math.multiplyExact(count,size);
                var col=original.segments.get(entry.getKey()).asSlice(Math.multiplyExact(start,size),bytes);
                data.put(entry.getKey(),col); direct.put(entry.getValue(),col); payload=Math.addExact(payload,bytes);
            }
            segments=java.util.Map.copyOf(data);payloadBytes=payload;
        }
        Колонки slice(long start,long count) {return new Колонки(this,start,count);}
        long bytes() {return payloadBytes;}
        void copyFrom(Колонки src) {for(var e:segments.entrySet()) e.getValue().copyFrom(src.segments.get(e.getKey()));}
    }

    Срез(MemorySegment segment, Вид вид) {
        this.segment = segment;
        this.вид = вид;
        this.dense = null; this.columns=null;
    }

    Срез(MemorySegment segment, Структуры.Описание dense) {
        this.segment=segment; this.вид=null; this.dense=dense; this.columns=null;
    }

    Срез(Колонки columns, Структуры.Описание dense) {
        this.segment=null; this.вид=null; this.dense=dense; this.columns=columns;
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public final MemorySegment нативный_сегмент() {
        if(segment==null)throw new IllegalArgumentException("SoA нельзя передать как один C-массив структур; требуется AoS");
        return segment;
    }
    final MemorySegment сегмент_C() {
        if(dense!=null && dense.std430) throw new IllegalArgumentException("std430 не является C-раскладкой; передайте явный нативный сегмент для сырого адреса");
        return нативный_сегмент();
    }
    public final boolean используется_std430() {return dense!=null && dense.std430;}
    public final void синхронизировать_файл() {
        if(segment==null || !segment.isMapped()) throw new IllegalStateException("Буфер не отображает файл");
        segment.force();
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public final Раскладка раскладка() {return columns==null ? Раскладка.AoS : Раскладка.SoA;}

    @Override public final java.util.Iterator<T> iterator() {
        return new java.util.Iterator<>() {
            long index;
            public boolean hasNext() {return index<размер();}
            public T next() {if(!hasNext()) throw new java.util.NoSuchElementException(); return получить(index++);}
        };
    }

    private long stride() { return dense==null ? вид.layout.byteSize() : dense.stride(); }
    public final long размер() { return columns==null ? segment.byteSize() / stride() : columns.count; }
    public final long размер_в_байтах() { return columns==null ? segment.byteSize() : columns.bytes(); }

    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public final Срез<T> срез(long начало, long длина) {
        Objects.checkFromIndexSize(начало, длина, размер());
        if(columns!=null) return new Срез<>(columns.slice(начало,длина),dense);
        long stride = stride();
        MemorySegment slice=segment.asSlice(начало * stride, длина * stride);
        return dense==null ? new Срез<>(slice, вид) : new Срез<>(slice, dense);
    }

    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public final Буфер<T> скопировать_в(Арена целевая) {
        return скопировать_в(целевая,раскладка());
    }

    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull,nonnull")
    public final Буфер<T> скопировать_в(Арена целевая, Раскладка layout) {
        Objects.requireNonNull(layout);
        if(layout==Раскладка.авто) layout=раскладка();
        if(dense!=null && dense.std430 && layout==Раскладка.SoA) throw new IllegalArgumentException("std430 требует непрерывный AoS");
        if(dense==null && layout==Раскладка.SoA) throw new IllegalArgumentException("SoA требует структуру");
        Буфер<T> result = dense==null ? new Буфер<>(целевая, размер(), вид) : целевая.выделить_структуры_описание(dense,размер(),layout);
        if(columns==null && result.columns==null) result.segment.copyFrom(segment);
        else if(columns!=null && result.columns!=null) result.columns.copyFrom(columns);
        else {
            Колонки c=columns!=null?columns:result.columns;
            MemorySegment aos=columns==null?segment:result.segment;
            for(var entry:c.fields.entrySet()) {
                long field=entry.getKey(), bytes=entry.getValue().layout().byteSize();
                MemorySegment col=c.segments.get(field);
                for(long i=0;i<размер();i++) {
                    long off=Math.addExact(Math.multiplyExact(i,stride()),field), ci=Math.multiplyExact(i,bytes);
                    if(columns==null) MemorySegment.copy(aos,off,col,ci,bytes);
                    else MemorySegment.copy(col,ci,aos,off,bytes);
                }
            }
        }
        return result;
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public final Буфер<T> скопировать_std430_в(Арена целевая) { return скопировать_формат(целевая,true); }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public final Буфер<T> скопировать_C_в(Арена целевая) { return скопировать_формат(целевая,false); }

    private Буфер<T> скопировать_формат(Арена целевая,boolean std430) {
        if(dense==null)throw new IllegalArgumentException("Преобразование бинарной раскладки требует структуру");
        if(dense.std430==std430)return скопировать_в(целевая,Раскладка.AoS);
        var target=std430?Структуры.описание_std430(dense.type):Структуры.описание(dense.type);
        Буфер<T> result=целевая.выделить_структуры_описание(target,размер(),Раскладка.AoS);
        for(var entry:dense.paths.entrySet()) {
            var from=entry.getValue();
            if(from.nested()!=null)continue;
            var to=target.поле(entry.getKey());
            for(long i=0;i<размер();i++) {
                long dst=Math.addExact(Math.multiplyExact(i,target.stride()),to.offset());
                if(from.type()==boolean.class) {
                    result.установить_логическое(i,entry.getKey(),получить_логическое(i,entry.getKey()));
                } else MemorySegment.copy(fieldSegment(from),fieldOffset(i,from),result.segment,dst,to.layout().byteSize());
            }
        }
        return result;
    }

    private void проверить(Вид ожидаемый) {
        if (вид != ожидаемый) throw new IllegalArgumentException("Неверный тип элемента буфера: " + вид);
    }

    public final int получить_целое32(long i) { проверить(Вид.ЦЕЛОЕ32); return segment.getAtIndex(ValueLayout.JAVA_INT, i); }
    public final long получить_целое64(long i) { проверить(Вид.ЦЕЛОЕ64); return segment.getAtIndex(ValueLayout.JAVA_LONG, i); }
    public final float получить_дробное32(long i) { проверить(Вид.ДРОБНОЕ32); return segment.getAtIndex(ValueLayout.JAVA_FLOAT, i); }
    public final double получить_дробное64(long i) { проверить(Вид.ДРОБНОЕ64); return segment.getAtIndex(ValueLayout.JAVA_DOUBLE, i); }
    public final byte получить_байт(long i) { проверить(Вид.БАЙТ); return segment.getAtIndex(ValueLayout.JAVA_BYTE, i); }
    public final short получить_целое16(long i) { проверить(Вид.ЦЕЛОЕ16); return segment.getAtIndex(ValueLayout.JAVA_SHORT, i); }
    public final char получить_символ(long i) { проверить(Вид.СИМВОЛ); return segment.getAtIndex(ValueLayout.JAVA_CHAR, i); }
    public final boolean получить_логическое(long i) { проверить(Вид.ЛОГИЧЕСКОЕ); return segment.getAtIndex(ValueLayout.JAVA_BOOLEAN, i); }

    public final void установить_целое32(long i, int v) { проверить(Вид.ЦЕЛОЕ32); segment.setAtIndex(ValueLayout.JAVA_INT, i, v); }
    public final void установить_целое64(long i, long v) { проверить(Вид.ЦЕЛОЕ64); segment.setAtIndex(ValueLayout.JAVA_LONG, i, v); }
    public final void установить_дробное32(long i, float v) { проверить(Вид.ДРОБНОЕ32); segment.setAtIndex(ValueLayout.JAVA_FLOAT, i, v); }
    public final void установить_дробное64(long i, double v) { проверить(Вид.ДРОБНОЕ64); segment.setAtIndex(ValueLayout.JAVA_DOUBLE, i, v); }
    public final void установить_байт(long i, byte v) { проверить(Вид.БАЙТ); segment.setAtIndex(ValueLayout.JAVA_BYTE, i, v); }
    public final void установить_целое16(long i, short v) { проверить(Вид.ЦЕЛОЕ16); segment.setAtIndex(ValueLayout.JAVA_SHORT, i, v); }
    public final void установить_символ(long i, char v) { проверить(Вид.СИМВОЛ); segment.setAtIndex(ValueLayout.JAVA_CHAR, i, v); }
    public final void установить_логическое(long i, boolean v) { проверить(Вид.ЛОГИЧЕСКОЕ); segment.setAtIndex(ValueLayout.JAVA_BOOLEAN, i, v); }

    private long elementOffset(long i) {
        return Math.multiplyExact(Objects.checkIndex(i,размер()),stride());
    }

    private Структуры.Поле field(String path,Class<?> expected) {
        if(dense==null) throw new IllegalArgumentException("Буфер не содержит структур");
        var field=dense.поле(path);
        if(field.type()!=expected) throw new IllegalArgumentException("Неверный тип поля: "+path);
        return field;
    }

    private long fieldOffset(long i,Структуры.Поле field) {
        return columns==null ? Math.addExact(elementOffset(i),field.offset()) : Math.multiplyExact(Objects.checkIndex(i,размер()),field.layout().byteSize());
    }

    private MemorySegment fieldSegment(Структуры.Поле f) {return columns==null?segment:columns.direct.get(f);}

    public final int получить_целое32(long i,String поле) { var f=field(поле,int.class); return (int)f.handle().get(fieldSegment(f),fieldOffset(i,f)); }
    public final void установить_целое32(long i,String поле,int v) { var f=field(поле,int.class); f.handle().set(fieldSegment(f),fieldOffset(i,f),v); }
    public final long получить_целое64(long i,String поле) { var f=field(поле,long.class); return (long)f.handle().get(fieldSegment(f),fieldOffset(i,f)); }
    public final void установить_целое64(long i,String поле,long v) { var f=field(поле,long.class); f.handle().set(fieldSegment(f),fieldOffset(i,f),v); }
    public final float получить_дробное32(long i,String поле) { var f=field(поле,float.class); return (float)f.handle().get(fieldSegment(f),fieldOffset(i,f)); }
    public final void установить_дробное32(long i,String поле,float v) { var f=field(поле,float.class); f.handle().set(fieldSegment(f),fieldOffset(i,f),v); }
    public final double получить_дробное64(long i,String поле) { var f=field(поле,double.class); return (double)f.handle().get(fieldSegment(f),fieldOffset(i,f)); }
    public final void установить_дробное64(long i,String поле,double v) { var f=field(поле,double.class); f.handle().set(fieldSegment(f),fieldOffset(i,f),v); }
    public final byte получить_байт(long i,String поле) { var f=field(поле,byte.class); return (byte)f.handle().get(fieldSegment(f),fieldOffset(i,f)); }
    public final void установить_байт(long i,String поле,byte v) { var f=field(поле,byte.class); f.handle().set(fieldSegment(f),fieldOffset(i,f),v); }
    public final short получить_целое16(long i,String поле) { var f=field(поле,short.class); return (short)f.handle().get(fieldSegment(f),fieldOffset(i,f)); }
    public final void установить_целое16(long i,String поле,short v) { var f=field(поле,short.class); f.handle().set(fieldSegment(f),fieldOffset(i,f),v); }
    public final char получить_символ(long i,String поле) { var f=field(поле,char.class); return (char)f.handle().get(fieldSegment(f),fieldOffset(i,f)); }
    public final void установить_символ(long i,String поле,char v) { var f=field(поле,char.class); f.handle().set(fieldSegment(f),fieldOffset(i,f),v); }
    public final boolean получить_логическое(long i,String поле) { var f=field(поле,boolean.class); return f.layout().byteSize()==4 ? (int)f.handle().get(fieldSegment(f),fieldOffset(i,f))!=0 : (boolean)f.handle().get(fieldSegment(f),fieldOffset(i,f)); }
    public final void установить_логическое(long i,String поле,boolean v) { var f=field(поле,boolean.class); if(f.layout().byteSize()==4) f.handle().set(fieldSegment(f),fieldOffset(i,f),v?1:0); else f.handle().set(fieldSegment(f),fieldOffset(i,f),v); }

    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    @SuppressWarnings("unchecked")
    public final T получить(long i) {
        if(dense!=null) { Objects.checkIndex(i,размер()); return (T)(columns==null?dense.read(segment,elementOffset(i)):dense.readColumns(columns,i,0)); }
        return (T) switch (вид) {
            case ЦЕЛОЕ32 -> Integer.valueOf(получить_целое32(i));
            case ЦЕЛОЕ64 -> Long.valueOf(получить_целое64(i));
            case ДРОБНОЕ32 -> Float.valueOf(получить_дробное32(i));
            case ДРОБНОЕ64 -> Double.valueOf(получить_дробное64(i));
            case БАЙТ -> Byte.valueOf(получить_байт(i));
            case ЦЕЛОЕ16 -> Short.valueOf(получить_целое16(i));
            case СИМВОЛ -> Character.valueOf(получить_символ(i));
            case ЛОГИЧЕСКОЕ -> Boolean.valueOf(получить_логическое(i));
        };
    }

    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull,nonnull")
    public final void установить(long i, T v) {
        Objects.requireNonNull(v, "Элементы буфера не могут быть пустыми");
        if(dense!=null) { Objects.checkIndex(i,размер()); if(columns==null)dense.write(segment,elementOffset(i),v); else dense.writeColumns(columns,i,0,v); return; }
        switch (вид) {
            case ЦЕЛОЕ32 -> установить_целое32(i, (Integer) v);
            case ЦЕЛОЕ64 -> установить_целое64(i, (Long) v);
            case ДРОБНОЕ32 -> установить_дробное32(i, (Float) v);
            case ДРОБНОЕ64 -> установить_дробное64(i, (Double) v);
            case БАЙТ -> установить_байт(i, (Byte) v);
            case ЦЕЛОЕ16 -> установить_целое16(i, (Short) v);
            case СИМВОЛ -> установить_символ(i, (Character) v);
            case ЛОГИЧЕСКОЕ -> установить_логическое(i, (Boolean) v);
        }
    }

    public final int получить_целое32$irk$kind(long i) { return segment.getAtIndex(ValueLayout.JAVA_INT, i); }
    public final long получить_целое64$irk$kind(long i) { return segment.getAtIndex(ValueLayout.JAVA_LONG, i); }
    public final float получить_дробное32$irk$kind(long i) { return segment.getAtIndex(ValueLayout.JAVA_FLOAT, i); }
    public final double получить_дробное64$irk$kind(long i) { return segment.getAtIndex(ValueLayout.JAVA_DOUBLE, i); }
    public final byte получить_байт$irk$kind(long i) { return segment.getAtIndex(ValueLayout.JAVA_BYTE, i); }
    public final short получить_целое16$irk$kind(long i) { return segment.getAtIndex(ValueLayout.JAVA_SHORT, i); }
    public final char получить_символ$irk$kind(long i) { return segment.getAtIndex(ValueLayout.JAVA_CHAR, i); }
    public final boolean получить_логическое$irk$kind(long i) { return segment.getAtIndex(ValueLayout.JAVA_BOOLEAN, i); }
    public final void установить_целое32$irk$kind(long i, int v) { segment.setAtIndex(ValueLayout.JAVA_INT, i, v); }
    public final void установить_целое64$irk$kind(long i, long v) { segment.setAtIndex(ValueLayout.JAVA_LONG, i, v); }
    public final void установить_дробное32$irk$kind(long i, float v) { segment.setAtIndex(ValueLayout.JAVA_FLOAT, i, v); }
    public final void установить_дробное64$irk$kind(long i, double v) { segment.setAtIndex(ValueLayout.JAVA_DOUBLE, i, v); }
    public final void установить_байт$irk$kind(long i, byte v) { segment.setAtIndex(ValueLayout.JAVA_BYTE, i, v); }
    public final void установить_целое16$irk$kind(long i, short v) { segment.setAtIndex(ValueLayout.JAVA_SHORT, i, v); }
    public final void установить_символ$irk$kind(long i, char v) { segment.setAtIndex(ValueLayout.JAVA_CHAR, i, v); }
    public final void установить_логическое$irk$kind(long i, boolean v) { segment.setAtIndex(ValueLayout.JAVA_BOOLEAN, i, v); }
}
