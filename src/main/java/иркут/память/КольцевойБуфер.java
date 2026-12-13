package иркут.память;

import java.util.Objects;
import иркут.рантайм.IrkutMetadata;

public final class КольцевойБуфер<T> {
    private final Object[] data;
    private final Срез<T> memory;
    private final int capacity;
    private int head,tail,size;
    public КольцевойБуфер(int ёмкость) {
        if(ёмкость<=0) throw new IllegalArgumentException("Ёмкость должна быть положительной");
        data=new Object[ёмкость]; memory=null;capacity=ёмкость;
    }
    public КольцевойБуфер(Срез<T> память) {
        memory=Objects.requireNonNull(память);
        capacity=Math.toIntExact(memory.размер());
        if(capacity<=0)throw new IllegalArgumentException("Ёмкость должна быть положительной");
        data=null;
    }
    public int ёмкость() {return capacity;}
    public int размер() {return size;}
    public boolean пустой() {return size==0;}
    public boolean полный() {return size==capacity;}
    private int next(int i) {return i==capacity-1?0:i+1;}
    public boolean добавить(T значение) {
        Objects.requireNonNull(значение);
        if(полный()) return false;
        if(memory!=null)memory.установить(tail,значение); else data[tail]=значение;
        tail=next(tail); size++; return true;
    }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    @SuppressWarnings("unchecked")
    public T первый() {
        if(пустой()) throw new java.util.NoSuchElementException("Буфер пуст");
        return memory==null?(T)data[head]:memory.получить(head);
    }
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public T извлечь() {
        T value=первый(); if(data!=null)data[head]=null; head=next(head); size--; return value;
    }
    public void сбросить() {if(data!=null)java.util.Arrays.fill(data,null); head=tail=size=0;}
    private Срез<T> primitiveMemory() {
        if(memory==null)throw new IllegalStateException("Для примитивного доступа требуется буфер памяти");
        return memory;
    }
    public boolean добавить_байт(byte значение) {
        var mem=primitiveMemory(); if(полный())return false;
        mem.установить_байт(tail,значение); tail=next(tail); size++; return true;
    }
    public byte первый_байт() {
        if(пустой())throw new java.util.NoSuchElementException("Буфер пуст");
        return primitiveMemory().получить_байт(head);
    }
    public byte извлечь_байт() {
        byte value=первый_байт(); head=next(head); size--; return value;
    }
    public boolean добавить_целое16(short значение) {
        var mem=primitiveMemory(); if(полный())return false;
        mem.установить_целое16(tail,значение); tail=next(tail); size++; return true;
    }
    public short первый_целое16() {
        if(пустой())throw new java.util.NoSuchElementException("Буфер пуст");
        return primitiveMemory().получить_целое16(head);
    }
    public short извлечь_целое16() {
        short value=первый_целое16(); head=next(head); size--; return value;
    }
    public boolean добавить_символ(char значение) {
        var mem=primitiveMemory(); if(полный())return false;
        mem.установить_символ(tail,значение); tail=next(tail); size++; return true;
    }
    public char первый_символ() {
        if(пустой())throw new java.util.NoSuchElementException("Буфер пуст");
        return primitiveMemory().получить_символ(head);
    }
    public char извлечь_символ() {
        char value=первый_символ(); head=next(head); size--; return value;
    }
    public boolean добавить_целое32(int значение) {
        var mem=primitiveMemory(); if(полный())return false;
        mem.установить_целое32(tail,значение); tail=next(tail); size++; return true;
    }
    public int первый_целое32() {
        if(пустой())throw new java.util.NoSuchElementException("Буфер пуст");
        return primitiveMemory().получить_целое32(head);
    }
    public int извлечь_целое32() {
        int value=первый_целое32(); head=next(head); size--; return value;
    }
    public boolean добавить_целое64(long значение) {
        var mem=primitiveMemory(); if(полный())return false;
        mem.установить_целое64(tail,значение); tail=next(tail); size++; return true;
    }
    public long первый_целое64() {
        if(пустой())throw new java.util.NoSuchElementException("Буфер пуст");
        return primitiveMemory().получить_целое64(head);
    }
    public long извлечь_целое64() {
        long value=первый_целое64(); head=next(head); size--; return value;
    }
    public boolean добавить_дробное32(float значение) {
        var mem=primitiveMemory(); if(полный())return false;
        mem.установить_дробное32(tail,значение); tail=next(tail); size++; return true;
    }
    public float первый_дробное32() {
        if(пустой())throw new java.util.NoSuchElementException("Буфер пуст");
        return primitiveMemory().получить_дробное32(head);
    }
    public float извлечь_дробное32() {
        float value=первый_дробное32(); head=next(head); size--; return value;
    }
    public boolean добавить_дробное64(double значение) {
        var mem=primitiveMemory(); if(полный())return false;
        mem.установить_дробное64(tail,значение); tail=next(tail); size++; return true;
    }
    public double первый_дробное64() {
        if(пустой())throw new java.util.NoSuchElementException("Буфер пуст");
        return primitiveMemory().получить_дробное64(head);
    }
    public double извлечь_дробное64() {
        double value=первый_дробное64(); head=next(head); size--; return value;
    }
    public boolean добавить_логическое(boolean значение) {
        var mem=primitiveMemory(); if(полный())return false;
        mem.установить_логическое(tail,значение); tail=next(tail); size++; return true;
    }
    public boolean первый_логическое() {
        if(пустой())throw new java.util.NoSuchElementException("Буфер пуст");
        return primitiveMemory().получить_логическое(head);
    }
    public boolean извлечь_логическое() {
        boolean value=первый_логическое(); head=next(head); size--; return value;
    }
}
