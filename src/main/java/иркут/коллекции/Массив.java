package иркут.коллекции;

import java.util.Arrays;

public final class Массив<T> implements Iterable<T> {
    private final Object storage;
    private final int kind;
    private final int size;
    public Массив(int size) { this(size, 0); }
    public Массив(int size, int kind) {
        if(size < 0)throw new NegativeArraySizeException("Длина: " + size);
        this.size=size;this.kind=kind;
        storage=switch(kind) {
            case 1 -> new int[size];
            case 2 -> new long[size];
            case 3 -> new double[size];
            case 4 -> new boolean[size];
            case 5 -> new float[size];
            case 6 -> new byte[size];
            case 7 -> new short[size];
            case 8 -> new char[size];
            case 0 -> new Object[size];
            default -> throw new IllegalArgumentException("Неизвестный код элемента массива: " + kind);
        };
    }
    public int размер() {return size;}
    private void check(int index) {if(index<0 || index>=size)throw new IndexOutOfBoundsException("Индекс: " + index+", размер: " + size);}
    @SuppressWarnings("unchecked")
    public T получить(int index) {
        check(index);
        return (T)switch(kind) {
            case 1 -> ((int[])storage)[index];
            case 2 -> ((long[])storage)[index];
            case 3 -> ((double[])storage)[index];
            case 4 -> ((boolean[])storage)[index];
            case 5 -> ((float[])storage)[index];
            case 6 -> ((byte[])storage)[index];
            case 7 -> ((short[])storage)[index];
            case 8 -> ((char[])storage)[index];
            default -> ((Object[])storage)[index];
        };
    }
    // Primitive getters avoid boxing for typed Irkut array iteration.
    // The object-storage fallback preserves interop with arrays constructed from Java.
    public int получить_целое32(int index) {
        check(index);
        return kind==1 ? ((int[])storage)[index] : ((Integer)((Object[])storage)[index]).intValue();
    }
    public long получить_целое64(int index) {
        check(index);
        return kind==2 ? ((long[])storage)[index] : ((Long)((Object[])storage)[index]).longValue();
    }
    public double получить_дробное64(int index) {
        check(index);
        return kind==3 ? ((double[])storage)[index] : ((Double)((Object[])storage)[index]).doubleValue();
    }
    public float получить_дробное32(int index) {
        check(index);
        return kind==5 ? ((float[])storage)[index] : ((Float)((Object[])storage)[index]).floatValue();
    }
    public boolean получить_логическое(int index) {
        check(index);
        return kind==4 ? ((boolean[])storage)[index] : ((Boolean)((Object[])storage)[index]).booleanValue();
    }
    public byte получить_байт(int index) {
        check(index);
        return kind==6 ? ((byte[])storage)[index] : ((Number)((Object[])storage)[index]).byteValue();
    }
    public short получить_целое16(int index) {
        check(index);
        return kind==7 ? ((short[])storage)[index] : ((Number)((Object[])storage)[index]).shortValue();
    }
    public char получить_символ(int index) {
        check(index);
        return kind==8 ? ((char[])storage)[index] : ((Character)((Object[])storage)[index]).charValue();
    }
    // Specialized setters keep primitive literals out of boxing conversions.
    public void установить_целое32(int index,int value) {
        check(index);
        if(kind==1) ((int[])storage)[index]=value;
        else if(kind==0) ((Object[])storage)[index]=value;
        else throw new IllegalStateException("Неверный тип массива");
    }
    public void установить_целое64(int index,long value) {
        check(index);
        if(kind==2) ((long[])storage)[index]=value;
        else if(kind==0) ((Object[])storage)[index]=value;
        else throw new IllegalStateException("Неверный тип массива");
    }
    public void установить_дробное64(int index,double value) {
        check(index);
        if(kind==3) ((double[])storage)[index]=value;
        else if(kind==0) ((Object[])storage)[index]=value;
        else throw new IllegalStateException("Неверный тип массива");
    }
    public void установить_дробное32(int index,float value) {
        check(index);
        if(kind==5) ((float[])storage)[index]=value;
        else if(kind==0) ((Object[])storage)[index]=value;
        else throw new IllegalStateException("Неверный тип массива");
    }
    public void установить_логическое(int index,boolean value) {
        check(index);
        if(kind==4) ((boolean[])storage)[index]=value;
        else if(kind==0) ((Object[])storage)[index]=value;
        else throw new IllegalStateException("Неверный тип массива");
    }
    public void установить_байт(int index,byte value) {
        check(index);
        if(kind==6) ((byte[])storage)[index]=value;
        else if(kind==0) ((Object[])storage)[index]=value;
        else throw new IllegalStateException("Неверный тип массива");
    }
    public void установить_целое16(int index,short value) {
        check(index);
        if(kind==7) ((short[])storage)[index]=value;
        else if(kind==0) ((Object[])storage)[index]=value;
        else throw new IllegalStateException("Неверный тип массива");
    }
    public void установить_символ(int index,char value) {
        check(index);
        if(kind==8) ((char[])storage)[index]=value;
        else if(kind==0) ((Object[])storage)[index]=value;
        else throw new IllegalStateException("Неверный тип массива");
    }
    public void установить(int index,T value) {
        check(index);
        switch(kind) {
            case 1 -> ((int[])storage)[index]=((Number)value).intValue();
            case 2 -> ((long[])storage)[index]=((Number)value).longValue();
            case 3 -> ((double[])storage)[index]=((Number)value).doubleValue();
            case 4 -> ((boolean[])storage)[index]=(Boolean)value;
            case 5 -> ((float[])storage)[index]=((Number)value).floatValue();
            case 6 -> ((byte[])storage)[index]=((Number)value).byteValue();
            case 7 -> ((short[])storage)[index]=((Number)value).shortValue();
            case 8 -> ((char[])storage)[index]=(Character)value;
            default -> ((Object[])storage)[index]=value;
        }
    }
    @Override public java.util.Iterator<T> iterator() {
        // A previous implementation copied and boxed the entire array on every
        // iterator() call. Iterate over the underlying storage instead: O(1) setup.
        return new java.util.Iterator<>() {
            private int index;
            @Override public boolean hasNext() {return index<size;}
            @Override public T next() {
                if(!hasNext())throw new java.util.NoSuchElementException();
                return получить(index++);
            }
        };
    }
    // Fast paths preserve the public deep-equality/hash contract while avoiding
    // a temporary boxed object per element for primitive-backed arrays.
    // A different storage kind may still compare equal element-by-element
    // (for example Object[] of Integer versus int[]), so only identical
    // primitive kinds are handled by these specialized paths.
    boolean одинаковыеПримитивы(Массив<?> other) {
        if(kind==0 || kind!=other.kind)return false;
        return switch(kind) {
            case 1 -> Arrays.equals((int[])storage,(int[])other.storage);
            case 2 -> Arrays.equals((long[])storage,(long[])other.storage);
            case 3 -> Arrays.equals((double[])storage,(double[])other.storage);
            case 4 -> Arrays.equals((boolean[])storage,(boolean[])other.storage);
            case 5 -> Arrays.equals((float[])storage,(float[])other.storage);
            case 6 -> Arrays.equals((byte[])storage,(byte[])other.storage);
            case 7 -> Arrays.equals((short[])storage,(short[])other.storage);
            case 8 -> Arrays.equals((char[])storage,(char[])other.storage);
            default -> throw new IllegalStateException("Неизвестный код массива: " + kind);
        };
    }
    boolean совместимыйПримитивныйТип(Массив<?> other) {return kind!=0 && kind==other.kind;}
    boolean примитивный() {return kind!=0;}
    int хешПримитивов() {
        return switch(kind) {
            case 1 -> Arrays.hashCode((int[])storage);
            case 2 -> Arrays.hashCode((long[])storage);
            case 3 -> Arrays.hashCode((double[])storage);
            case 4 -> Arrays.hashCode((boolean[])storage);
            case 5 -> Arrays.hashCode((float[])storage);
            case 6 -> Arrays.hashCode((byte[])storage);
            case 7 -> Arrays.hashCode((short[])storage);
            case 8 -> Arrays.hashCode((char[])storage);
            default -> throw new IllegalStateException("Хеш не-примитивного массива");
        };
    }
    @Override public String toString() {
        return switch(kind) {
            case 1 -> Arrays.toString((int[])storage);
            case 2 -> Arrays.toString((long[])storage);
            case 3 -> Arrays.toString((double[])storage);
            case 4 -> Arrays.toString((boolean[])storage);
            case 5 -> Arrays.toString((float[])storage);
            case 6 -> Arrays.toString((byte[])storage);
            case 7 -> Arrays.toString((short[])storage);
            case 8 -> Arrays.toString((char[])storage);
            case 0 -> Arrays.toString((Object[])storage);
            default -> throw new IllegalStateException("Неизвестный код массива: " + kind);
        };
    }
    @Override public boolean equals(Object other) {return СтруктурноеРавенство.равны(this,other);}
    @Override public int hashCode() {return СтруктурноеРавенство.хеш(this);}

    public int получить_целое32$irk$bounded(int index) {
        return kind==1 ? ((int[])storage)[index] : ((Integer)((Object[])storage)[index]).intValue();
    }
    public long получить_целое64$irk$bounded(int index) {
        return kind==2 ? ((long[])storage)[index] : ((Long)((Object[])storage)[index]).longValue();
    }
    public double получить_дробное64$irk$bounded(int index) {
        return kind==3 ? ((double[])storage)[index] : ((Double)((Object[])storage)[index]).doubleValue();
    }
    public float получить_дробное32$irk$bounded(int index) {
        return kind==5 ? ((float[])storage)[index] : ((Float)((Object[])storage)[index]).floatValue();
    }
    public boolean получить_логическое$irk$bounded(int index) {
        return kind==4 ? ((boolean[])storage)[index] : ((Boolean)((Object[])storage)[index]).booleanValue();
    }
    public byte получить_байт$irk$bounded(int index) {
        return kind==6 ? ((byte[])storage)[index] : ((Number)((Object[])storage)[index]).byteValue();
    }
    public short получить_целое16$irk$bounded(int index) {
        return kind==7 ? ((short[])storage)[index] : ((Number)((Object[])storage)[index]).shortValue();
    }
    public char получить_символ$irk$bounded(int index) {
        return kind==8 ? ((char[])storage)[index] : ((Character)((Object[])storage)[index]).charValue();
    }
    public void установить_целое32$irk$bounded(int index,int value) {
        if(kind==1) ((int[])storage)[index]=value;
        else if(kind==0) ((Object[])storage)[index]=value;
        else throw new IllegalStateException("Неверный тип массива");
    }
    public void установить_целое64$irk$bounded(int index,long value) {
        if(kind==2) ((long[])storage)[index]=value;
        else if(kind==0) ((Object[])storage)[index]=value;
        else throw new IllegalStateException("Неверный тип массива");
    }
    public void установить_дробное64$irk$bounded(int index,double value) {
        if(kind==3) ((double[])storage)[index]=value;
        else if(kind==0) ((Object[])storage)[index]=value;
        else throw new IllegalStateException("Неверный тип массива");
    }
    public void установить_дробное32$irk$bounded(int index,float value) {
        if(kind==5) ((float[])storage)[index]=value;
        else if(kind==0) ((Object[])storage)[index]=value;
        else throw new IllegalStateException("Неверный тип массива");
    }
    public void установить_логическое$irk$bounded(int index,boolean value) {
        if(kind==4) ((boolean[])storage)[index]=value;
        else if(kind==0) ((Object[])storage)[index]=value;
        else throw new IllegalStateException("Неверный тип массива");
    }
    public void установить_байт$irk$bounded(int index,byte value) {
        if(kind==6) ((byte[])storage)[index]=value;
        else if(kind==0) ((Object[])storage)[index]=value;
        else throw new IllegalStateException("Неверный тип массива");
    }
    public void установить_целое16$irk$bounded(int index,short value) {
        if(kind==7) ((short[])storage)[index]=value;
        else if(kind==0) ((Object[])storage)[index]=value;
        else throw new IllegalStateException("Неверный тип массива");
    }
    public void установить_символ$irk$bounded(int index,char value) {
        if(kind==8) ((char[])storage)[index]=value;
        else if(kind==0) ((Object[])storage)[index]=value;
        else throw new IllegalStateException("Неверный тип массива");
    }
}
