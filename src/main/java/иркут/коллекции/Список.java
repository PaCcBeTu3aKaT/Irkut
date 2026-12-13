package иркут.коллекции;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.ConcurrentModificationException;
import java.util.Iterator;
import java.util.NoSuchElementException;
import java.lang.reflect.Array;

public final class Список<T> implements Iterable<T> {
    private ArrayList<T> values;
    private Object storage;
    private int kind;
    private int size;
    private int version;

    public Список() { values = new ArrayList<>(); }
    public Список(int kind, int capacity) {
        if (capacity < 0) throw new IllegalArgumentException("Отрицательная ёмкость");
        this.kind = kind;
        storage = switch (kind) {
            case 1 -> new int[capacity];
            case 2 -> new long[capacity];
            case 3 -> new double[capacity];
            case 4 -> new boolean[capacity];
            case 5 -> new float[capacity];
            case 6 -> new byte[capacity];
            case 7 -> new short[capacity];
            case 8 -> new char[capacity];
            case 0 -> null;
            default -> throw new IllegalArgumentException("Неизвестный тип списка: " + kind);
        };
        if (kind == 0) values = new ArrayList<>(capacity);
    }

    @SuppressWarnings("unchecked")
    private ArrayList<T> boxed() {
        if (values == null) {
            ArrayList<T> replacement = new ArrayList<>(size);
            for (int i = 0; i < size; i++) replacement.add((T) Array.get(storage, i));
            values = replacement;
            storage = null;
            kind = 0;
        }
        return values;
    }
    private void check(int index) {
        java.util.Objects.checkIndex(index, размер());
    }
    private void ensureCapacity() {
        int capacity = Array.getLength(storage);
        if (size < capacity) return;
        if (size == Integer.MAX_VALUE) throw new OutOfMemoryError("Список слишком велик");
        int next = (int) Math.min(Integer.MAX_VALUE, Math.max((long) size + 1, capacity == 0 ? 10L : (long) capacity + Math.max(1, capacity >> 1)));
        storage = switch (kind) {
            case 1 -> Arrays.copyOf((int[]) storage, next);
            case 2 -> Arrays.copyOf((long[]) storage, next);
            case 3 -> Arrays.copyOf((double[]) storage, next);
            case 4 -> Arrays.copyOf((boolean[]) storage, next);
            case 5 -> Arrays.copyOf((float[]) storage, next);
            case 6 -> Arrays.copyOf((byte[]) storage, next);
            case 7 -> Arrays.copyOf((short[]) storage, next);
            case 8 -> Arrays.copyOf((char[]) storage, next);
            default -> throw new IllegalStateException("Неизвестный тип списка");
        };
    }
    public void добавить(T item) { boxed().add(item); version++; }
    public T получить(int index) { check(index); return boxed().get(index); }
    public void установить(int index, T item) { check(index); boxed().set(index, item); }
    public T удалить(int index) { check(index); T item = boxed().remove(index); version++; return item; }
    public T удалить_по_индексу(int index) { return удалить(index); }
    public int размер() { return values == null ? size : values.size(); }
    public boolean пустой() { return размер() == 0; }
    public boolean содержит(T item) { return boxed().contains(item); }
    public void очистить() { if (values == null) size = 0; else values.clear(); version++; }
    @Override public Iterator<T> iterator() {
        boxed();
        return new Iterator<>() {
            private int index;
            private int last = -1;
            private int expected = version;
            private void checkVersion() { if (expected != version) throw new ConcurrentModificationException(); }
            @Override public boolean hasNext() { return index != размер(); }
            @Override public T next() {
                checkVersion();
                if (index >= размер()) throw new NoSuchElementException();
                T value = values.get(index);
                last = index++;
                return value;
            }
            @Override public void remove() {
                if (last < 0) throw new IllegalStateException();
                checkVersion();
                Список.this.удалить(last);
                index = last;
                last = -1;
                expected = version;
            }
        };
    }
    @Override public boolean equals(Object other) { return СтруктурноеРавенство.равны(this, other); }
    @Override public int hashCode() { return СтруктурноеРавенство.хеш(this); }
    boolean примитивный() { return kind != 0; }
    boolean совместимыйПримитивныйТип(Список<?> other) { return kind != 0 && kind == other.kind; }
    boolean одинаковыеПримитивы(Список<?> other) {
        if (!совместимыйПримитивныйТип(other) || size != other.size) return false;
        return switch (kind) {
            case 1 -> Arrays.equals((int[]) storage, 0, size, (int[]) other.storage, 0, size);
            case 2 -> Arrays.equals((long[]) storage, 0, size, (long[]) other.storage, 0, size);
            case 3 -> Arrays.equals((double[]) storage, 0, size, (double[]) other.storage, 0, size);
            case 4 -> Arrays.equals((boolean[]) storage, 0, size, (boolean[]) other.storage, 0, size);
            case 5 -> Arrays.equals((float[]) storage, 0, size, (float[]) other.storage, 0, size);
            case 6 -> Arrays.equals((byte[]) storage, 0, size, (byte[]) other.storage, 0, size);
            case 7 -> Arrays.equals((short[]) storage, 0, size, (short[]) other.storage, 0, size);
            case 8 -> Arrays.equals((char[]) storage, 0, size, (char[]) other.storage, 0, size);
            default -> throw new IllegalStateException("Неизвестный тип списка");
        };
    }
    int хешПримитивов() {
        int hash = 1;
        switch (kind) {
            case 1 -> { int[] a = (int[]) storage; for (int i = 0; i < size; i++) hash = 31 * hash + Integer.hashCode(a[i]); }
            case 2 -> { long[] a = (long[]) storage; for (int i = 0; i < size; i++) hash = 31 * hash + Long.hashCode(a[i]); }
            case 3 -> { double[] a = (double[]) storage; for (int i = 0; i < size; i++) hash = 31 * hash + Double.hashCode(a[i]); }
            case 4 -> { boolean[] a = (boolean[]) storage; for (int i = 0; i < size; i++) hash = 31 * hash + Boolean.hashCode(a[i]); }
            case 5 -> { float[] a = (float[]) storage; for (int i = 0; i < size; i++) hash = 31 * hash + Float.hashCode(a[i]); }
            case 6 -> { byte[] a = (byte[]) storage; for (int i = 0; i < size; i++) hash = 31 * hash + Byte.hashCode(a[i]); }
            case 7 -> { short[] a = (short[]) storage; for (int i = 0; i < size; i++) hash = 31 * hash + Short.hashCode(a[i]); }
            case 8 -> { char[] a = (char[]) storage; for (int i = 0; i < size; i++) hash = 31 * hash + Character.hashCode(a[i]); }
            default -> throw new IllegalStateException("Неизвестный тип списка");
        }
        return hash;
    }
    @Override public String toString() {
        if (kind == 0) return values.toString();
        StringBuilder text = new StringBuilder("[");
        for (int i = 0; i < size; i++) {
            if (i > 0) text.append(", ");
            switch (kind) {
                case 1 -> text.append(((int[]) storage)[i]);
                case 2 -> text.append(((long[]) storage)[i]);
                case 3 -> text.append(((double[]) storage)[i]);
                case 4 -> text.append(((boolean[]) storage)[i]);
                case 5 -> text.append(((float[]) storage)[i]);
                case 6 -> text.append(((byte[]) storage)[i]);
                case 7 -> text.append(((short[]) storage)[i]);
                case 8 -> text.append(((char[]) storage)[i]);
                default -> throw new IllegalStateException("Неизвестный тип списка");
            }
        }
        return text.append(']').toString();
    }

    public Cursor итератор_примитивов() { return new Cursor(this); }

    public static final class Cursor {
        private final Список<?> list;
        private final int expectedVersion;
        private int index;
        private Cursor(Список<?> list) { this.list = list; this.expectedVersion = list.version; }
        public boolean hasNext() { return index != list.размер(); }
        private int nextIndex() {
            if (expectedVersion != list.version) throw new ConcurrentModificationException();
            if (index >= list.размер()) throw new NoSuchElementException();
            return index++;
        }
        public int следующий_целое32() { return list.получить_целое32(nextIndex()); }
        public long следующий_целое64() { return list.получить_целое64(nextIndex()); }
        public double следующий_дробное64() { return list.получить_дробное64(nextIndex()); }
        public boolean следующий_логическое() { return list.получить_логическое(nextIndex()); }
        public float следующий_дробное32() { return list.получить_дробное32(nextIndex()); }
        public byte следующий_байт() { return list.получить_байт(nextIndex()); }
        public short следующий_целое16() { return list.получить_целое16(nextIndex()); }
        public char следующий_символ() { return list.получить_символ(nextIndex()); }
    }

    @SuppressWarnings("unchecked")
    public void добавить_целое32(int value) {
        if (kind == 1) { ensureCapacity(); ((int[]) storage)[size++] = value; version++; }
        else добавить((T) Integer.valueOf(value));
    }
    public int получить_целое32(int index) {
        check(index);
        return kind == 1 ? ((int[]) storage)[index] : (Integer) boxed().get(index);
    }
    @SuppressWarnings("unchecked")
    public void установить_целое32(int index, int value) {
        check(index);
        if (kind == 1) ((int[]) storage)[index] = value;
        else установить(index, (T) Integer.valueOf(value));
    }
    public int удалить_целое32(int index) {
        check(index);
        if (kind != 1) return (Integer) удалить(index);
        int[] a = (int[]) storage;
        int value = a[index];
        System.arraycopy(a, index + 1, a, index, --size - index);
        version++;
        return value;
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_целое32(int value) {
        if (kind != 1) return содержит((T) Integer.valueOf(value));
        int[] a = (int[]) storage;
        for (int i = 0; i < size; i++) if (value == a[i]) return true;
        return false;
    }
    @SuppressWarnings("unchecked")
    public void добавить_целое64(long value) {
        if (kind == 2) { ensureCapacity(); ((long[]) storage)[size++] = value; version++; }
        else добавить((T) Long.valueOf(value));
    }
    public long получить_целое64(int index) {
        check(index);
        return kind == 2 ? ((long[]) storage)[index] : (Long) boxed().get(index);
    }
    @SuppressWarnings("unchecked")
    public void установить_целое64(int index, long value) {
        check(index);
        if (kind == 2) ((long[]) storage)[index] = value;
        else установить(index, (T) Long.valueOf(value));
    }
    public long удалить_целое64(int index) {
        check(index);
        if (kind != 2) return (Long) удалить(index);
        long[] a = (long[]) storage;
        long value = a[index];
        System.arraycopy(a, index + 1, a, index, --size - index);
        version++;
        return value;
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_целое64(long value) {
        if (kind != 2) return содержит((T) Long.valueOf(value));
        long[] a = (long[]) storage;
        for (int i = 0; i < size; i++) if (value == a[i]) return true;
        return false;
    }
    @SuppressWarnings("unchecked")
    public void добавить_дробное64(double value) {
        if (kind == 3) { ensureCapacity(); ((double[]) storage)[size++] = value; version++; }
        else добавить((T) Double.valueOf(value));
    }
    public double получить_дробное64(int index) {
        check(index);
        return kind == 3 ? ((double[]) storage)[index] : (Double) boxed().get(index);
    }
    @SuppressWarnings("unchecked")
    public void установить_дробное64(int index, double value) {
        check(index);
        if (kind == 3) ((double[]) storage)[index] = value;
        else установить(index, (T) Double.valueOf(value));
    }
    public double удалить_дробное64(int index) {
        check(index);
        if (kind != 3) return (Double) удалить(index);
        double[] a = (double[]) storage;
        double value = a[index];
        System.arraycopy(a, index + 1, a, index, --size - index);
        version++;
        return value;
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_дробное64(double value) {
        if (kind != 3) return содержит((T) Double.valueOf(value));
        double[] a = (double[]) storage;
        for (int i = 0; i < size; i++) if (Double.doubleToLongBits(value) == Double.doubleToLongBits(a[i])) return true;
        return false;
    }
    @SuppressWarnings("unchecked")
    public void добавить_логическое(boolean value) {
        if (kind == 4) { ensureCapacity(); ((boolean[]) storage)[size++] = value; version++; }
        else добавить((T) Boolean.valueOf(value));
    }
    public boolean получить_логическое(int index) {
        check(index);
        return kind == 4 ? ((boolean[]) storage)[index] : (Boolean) boxed().get(index);
    }
    @SuppressWarnings("unchecked")
    public void установить_логическое(int index, boolean value) {
        check(index);
        if (kind == 4) ((boolean[]) storage)[index] = value;
        else установить(index, (T) Boolean.valueOf(value));
    }
    public boolean удалить_логическое(int index) {
        check(index);
        if (kind != 4) return (Boolean) удалить(index);
        boolean[] a = (boolean[]) storage;
        boolean value = a[index];
        System.arraycopy(a, index + 1, a, index, --size - index);
        version++;
        return value;
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_логическое(boolean value) {
        if (kind != 4) return содержит((T) Boolean.valueOf(value));
        boolean[] a = (boolean[]) storage;
        for (int i = 0; i < size; i++) if (value == a[i]) return true;
        return false;
    }
    @SuppressWarnings("unchecked")
    public void добавить_дробное32(float value) {
        if (kind == 5) { ensureCapacity(); ((float[]) storage)[size++] = value; version++; }
        else добавить((T) Float.valueOf(value));
    }
    public float получить_дробное32(int index) {
        check(index);
        return kind == 5 ? ((float[]) storage)[index] : (Float) boxed().get(index);
    }
    @SuppressWarnings("unchecked")
    public void установить_дробное32(int index, float value) {
        check(index);
        if (kind == 5) ((float[]) storage)[index] = value;
        else установить(index, (T) Float.valueOf(value));
    }
    public float удалить_дробное32(int index) {
        check(index);
        if (kind != 5) return (Float) удалить(index);
        float[] a = (float[]) storage;
        float value = a[index];
        System.arraycopy(a, index + 1, a, index, --size - index);
        version++;
        return value;
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_дробное32(float value) {
        if (kind != 5) return содержит((T) Float.valueOf(value));
        float[] a = (float[]) storage;
        for (int i = 0; i < size; i++) if (Float.floatToIntBits(value) == Float.floatToIntBits(a[i])) return true;
        return false;
    }
    @SuppressWarnings("unchecked")
    public void добавить_байт(byte value) {
        if (kind == 6) { ensureCapacity(); ((byte[]) storage)[size++] = value; version++; }
        else добавить((T) Byte.valueOf(value));
    }
    public byte получить_байт(int index) {
        check(index);
        return kind == 6 ? ((byte[]) storage)[index] : (Byte) boxed().get(index);
    }
    @SuppressWarnings("unchecked")
    public void установить_байт(int index, byte value) {
        check(index);
        if (kind == 6) ((byte[]) storage)[index] = value;
        else установить(index, (T) Byte.valueOf(value));
    }
    public byte удалить_байт(int index) {
        check(index);
        if (kind != 6) return (Byte) удалить(index);
        byte[] a = (byte[]) storage;
        byte value = a[index];
        System.arraycopy(a, index + 1, a, index, --size - index);
        version++;
        return value;
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_байт(byte value) {
        if (kind != 6) return содержит((T) Byte.valueOf(value));
        byte[] a = (byte[]) storage;
        for (int i = 0; i < size; i++) if (value == a[i]) return true;
        return false;
    }
    @SuppressWarnings("unchecked")
    public void добавить_целое16(short value) {
        if (kind == 7) { ensureCapacity(); ((short[]) storage)[size++] = value; version++; }
        else добавить((T) Short.valueOf(value));
    }
    public short получить_целое16(int index) {
        check(index);
        return kind == 7 ? ((short[]) storage)[index] : (Short) boxed().get(index);
    }
    @SuppressWarnings("unchecked")
    public void установить_целое16(int index, short value) {
        check(index);
        if (kind == 7) ((short[]) storage)[index] = value;
        else установить(index, (T) Short.valueOf(value));
    }
    public short удалить_целое16(int index) {
        check(index);
        if (kind != 7) return (Short) удалить(index);
        short[] a = (short[]) storage;
        short value = a[index];
        System.arraycopy(a, index + 1, a, index, --size - index);
        version++;
        return value;
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_целое16(short value) {
        if (kind != 7) return содержит((T) Short.valueOf(value));
        short[] a = (short[]) storage;
        for (int i = 0; i < size; i++) if (value == a[i]) return true;
        return false;
    }
    @SuppressWarnings("unchecked")
    public void добавить_символ(char value) {
        if (kind == 8) { ensureCapacity(); ((char[]) storage)[size++] = value; version++; }
        else добавить((T) Character.valueOf(value));
    }
    public char получить_символ(int index) {
        check(index);
        return kind == 8 ? ((char[]) storage)[index] : (Character) boxed().get(index);
    }
    @SuppressWarnings("unchecked")
    public void установить_символ(int index, char value) {
        check(index);
        if (kind == 8) ((char[]) storage)[index] = value;
        else установить(index, (T) Character.valueOf(value));
    }
    public char удалить_символ(int index) {
        check(index);
        if (kind != 8) return (Character) удалить(index);
        char[] a = (char[]) storage;
        char value = a[index];
        System.arraycopy(a, index + 1, a, index, --size - index);
        version++;
        return value;
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_символ(char value) {
        if (kind != 8) return содержит((T) Character.valueOf(value));
        char[] a = (char[]) storage;
        for (int i = 0; i < size; i++) if (value == a[i]) return true;
        return false;
    }
}
