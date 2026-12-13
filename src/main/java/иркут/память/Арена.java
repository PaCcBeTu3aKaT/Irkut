package иркут.память;

import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SegmentAllocator;
import java.lang.foreign.MemoryLayout;
import иркут.рантайм.IrkutMetadata;

public final class Арена implements AutoCloseable {
    private final Arena arena;
    private final SegmentAllocator allocator;

    private Арена(Arena arena, long capacity, boolean fixed) {
        this.arena = arena;
        try {
            this.allocator = fixed ? SegmentAllocator.slicingAllocator(arena.allocate(capacity, 16)) : arena;
        } catch (RuntimeException | Error failure) {
            arena.close();
            throw failure;
        }
    }

    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Арена локальная() { return new Арена(Arena.ofConfined(), 0, false); }
    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Арена локальная(long ёмкость) { return new Арена(Arena.ofConfined(), ёмкость, true); }
    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Арена общая() { return new Арена(Arena.ofShared(), 0, false); }
    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Арена общая(long ёмкость) { return new Арена(Arena.ofShared(), ёмкость, true); }
    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Арена авто() { return new Арена(Arena.ofAuto(), 0, false); }

    synchronized MemorySegment выделить(long count, MemoryLayout layout) {
        if (count < 0) throw new IllegalArgumentException("Отрицательный размер буфера");
        long bytes = Math.multiplyExact(count, layout.byteSize());
        return выделить_байты(bytes,layout.byteAlignment());
    }

    synchronized MemorySegment выделить_байты(long bytes,long alignment) {
        if(!arena.scope().isAlive()) throw new IllegalStateException("Арена закрыта");
        return allocator.allocate(bytes,alignment);
    }

    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Буфер<Integer> выделить_целое32(long размер) { return new Буфер<>(this, размер, Срез.Вид.ЦЕЛОЕ32); }
    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Буфер<Long> выделить_целое64(long размер) { return new Буфер<>(this, размер, Срез.Вид.ЦЕЛОЕ64); }
    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Буфер<Float> выделить_дробное32(long размер) { return new Буфер<>(this, размер, Срез.Вид.ДРОБНОЕ32); }
    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Буфер<Double> выделить_дробное64(long размер) { return new Буфер<>(this, размер, Срез.Вид.ДРОБНОЕ64); }
    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Буфер<Byte> выделить_байт(long размер) { return new Буфер<>(this, размер, Срез.Вид.БАЙТ); }
    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Буфер<Short> выделить_целое16(long размер) { return new Буфер<>(this, размер, Срез.Вид.ЦЕЛОЕ16); }
    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Буфер<Character> выделить_символ(long размер) { return new Буфер<>(this, размер, Срез.Вид.СИМВОЛ); }
    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Буфер<Boolean> выделить_логическое(long размер) { return new Буфер<>(this, размер, Срез.Вид.ЛОГИЧЕСКОЕ); }

    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull,nonnull")
    public <T> Буфер<T> выделить_структуры(Class<T> тип, long размер) { var annotation=тип.getAnnotation(РаскладкаДанных.class); return выделить_структуры(тип,размер,annotation==null?Раскладка.AoS:annotation.value()); }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull,nonnull")
    public <T> Буфер<T> выделить_std430(Class<T> тип,long размер) {
        return выделить_структуры_описание(Структуры.описание_std430(тип),размер,Раскладка.AoS);
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull,nonnull")
    public <T> Буфер<T> выделить(Class<T> тип,long размер) {
        java.util.Objects.requireNonNull(тип);
        Срез.Вид kind = тип==Integer.class || тип==int.class ? Срез.Вид.ЦЕЛОЕ32 :
            тип==Long.class || тип==long.class ? Срез.Вид.ЦЕЛОЕ64 :
            тип==Float.class || тип==float.class ? Срез.Вид.ДРОБНОЕ32 :
            тип==Double.class || тип==double.class ? Срез.Вид.ДРОБНОЕ64 :
            тип==Byte.class || тип==byte.class ? Срез.Вид.БАЙТ :
            тип==Short.class || тип==short.class ? Срез.Вид.ЦЕЛОЕ16 :
            тип==Character.class || тип==char.class ? Срез.Вид.СИМВОЛ :
            тип==Boolean.class || тип==boolean.class ? Срез.Вид.ЛОГИЧЕСКОЕ : null;
        return kind==null?выделить_структуры(тип,размер):new Буфер<>(this,размер,kind);
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull,nonnull,nonnull")
    public <T> Буфер<T> выделить(Class<T> тип,long размер,Раскладка layout) {
        return выделить_структуры(тип,размер,layout);
    }

    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull,nonnull,nonnull")
    public <T> Буфер<T> выделить_структуры(Class<T> тип, long размер, Раскладка layout) {
        return выделить_структуры_описание(Структуры.описание(тип),размер,layout);
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull,nonnull,nonnull")
    public <T> Буфер<T> выделить_профиль(Class<T> type,long size,int hotFields) {
        var annotation=type.getAnnotation(РаскладкаДанных.class);
        if(annotation==null||annotation.value()!=Раскладка.авто)return выделить(type,size);
        return выделить_профиль(type,size,Раскладка.авто,hotFields);
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull,nonnull,nonnull,nonnull")
    public <T> Буфер<T> выделить_профиль(Class<T> type,long size,Раскладка layout,int hotFields) {
        java.util.Objects.requireNonNull(layout);
        var dense=Структуры.описание(type);
        if(layout==Раскладка.авто)layout=выбрать_раскладку(dense,size,hotFields);
        return выделить_структуры_описание(dense,size,layout);
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull,nonnull,nonnull")
    public <T> Буфер<T> выделить_структуры_профиль(Class<T> type,long size,int hotFields) {
        var annotation=type.getAnnotation(РаскладкаДанных.class);
        if(annotation==null||annotation.value()!=Раскладка.авто)return выделить_структуры(type,size);
        return выделить_профиль(type,size,Раскладка.авто,hotFields);
    }

    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull,nonnull,nonnull,nonnull")
    public <T> Буфер<T> выделить_структуры_профиль(Class<T> type,long size,Раскладка layout,int hotFields) {
        return выделить_профиль(type,size,layout,hotFields);
    }

    static Раскладка выбрать_раскладку(Структуры.Описание dense,long size,int hotFields) {
        if(size<64||hotFields<=0)return Раскладка.AoS;
        var widths=dense.paths.values().stream().filter(f->f.nested()==null).map(f->f.layout().byteSize()).sorted(java.util.Comparator.reverseOrder()).toList();
        if(hotFields>=widths.size())return Раскладка.AoS;
        double active=0;
        for(int i=0;i<hotFields;i++)active+=widths.get(i);
        double aos=(double)size*dense.layout.byteSize();
        double soa=size*active+64.0*widths.size();
        return soa<=aos*0.8?Раскладка.SoA:Раскладка.AoS;
    }

    <T> Буфер<T> выделить_структуры_описание(Структуры.Описание dense,long size,Раскладка layout) {
        java.util.Objects.requireNonNull(layout);
        return layout==Раскладка.SoA?new Буфер<>(new Срез.Колонки(this,size,dense),dense):new Буфер<>(this,size,dense);
    }

    @IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull,nonnull,nonnull,nonnull")
    public Буфер<Byte> отобразить_файл(String путь,long смещение,long длина,boolean запись) throws java.io.IOException {
        if(смещение<0 || длина<0) throw new IllegalArgumentException("Отрицательный диапазон отображения");
        long end=Math.addExact(смещение,длина);
        var mode=запись?java.nio.channels.FileChannel.MapMode.READ_WRITE:java.nio.channels.FileChannel.MapMode.READ_ONLY;
        var options=запись?java.util.Set.of(java.nio.file.StandardOpenOption.READ,java.nio.file.StandardOpenOption.WRITE):java.util.Set.of(java.nio.file.StandardOpenOption.READ);
        try(var channel=java.nio.channels.FileChannel.open(java.nio.file.Path.of(путь),options)) {
            if(end>channel.size()) throw new IllegalArgumentException("Отображение выходит за границы файла");
            return new Буфер<>(channel.map(mode,смещение,длина,arena),Срез.Вид.БАЙТ);
        }
    }

    Arena ffmArena() { return arena; }
    public boolean открыта() { return arena.scope().isAlive(); }
    @Override public synchronized void close() { arena.close(); }
}
