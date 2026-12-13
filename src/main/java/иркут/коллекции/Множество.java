package иркут.коллекции;

import java.util.LinkedHashSet;

public final class Множество<T> implements Iterable<T> {
    private LinkedHashSet<T> values;
    private PrimitiveHashTable table;
    private int version;

    public Множество() { values = new LinkedHashSet<>(); }
    public Множество(int kind) { table = new PrimitiveHashTable(kind, 0); }
    @SuppressWarnings("unchecked")
    private LinkedHashSet<T> boxed() {
        if (values == null) {
            var result = new LinkedHashSet<T>();
            for (int i = table.head; i >= 0; i = table.next(i))
                result.add((T) PrimitiveHashTable.boxed(table.keyKind, table.keyAt(i)));
            values = result;
            table = null;
        }
        return values;
    }
    public boolean добавить(T item) { return changed(boxed().add(item)); }
    public boolean содержит(T item) { return boxed().contains(item); }
    public boolean удалить(T item) { return changed(boxed().remove(item)); }
    public int размер() { return table != null ? table.size : values.size(); }
    public boolean пустое() { return размер() == 0; }
    public void очистить() { if (table != null) table.clear(); else values.clear(); version++; }
    private boolean changed(boolean changed) { if (changed) version++; return changed; }
    @Override public java.util.Iterator<T> iterator() {
        var delegate = boxed().iterator();
        return new java.util.Iterator<>() {
            public boolean hasNext() { return delegate.hasNext(); }
            public T next() { return delegate.next(); }
            public void remove() { delegate.remove(); version++; }
        };
    }
    public Cursor итератор_примитивов() { return new Cursor(); }
    public final class Cursor {
        private final int expected = version;
        private int index = table == null ? -1 : table.head;
        private int count;
        private java.util.Iterator<T> iterator = table == null ? values.iterator() : null;
        public boolean hasNext() { return iterator != null ? iterator.hasNext() : index >= 0; }
        private void checkVersion() { if (version != expected) throw new java.util.ConcurrentModificationException(); }
        private long nextBits() {
            if (index < 0) throw new java.util.NoSuchElementException();
            long result = table.keyAt(index);
            index = table.next(index);
            count++;
            return result;
        }
        private T nextBoxed() {
            if (iterator == null) {
                iterator = boxed().iterator();
                for (int i = 0; i < count; i++) iterator.next();
            }
            return iterator.next();
        }
        public int следующий_целое32() {
            checkVersion();
            return table != null && table.keyKind == 1 ? (int)nextBits() : (Integer) nextBoxed();
        }
        public long следующий_целое64() {
            checkVersion();
            return table != null && table.keyKind == 2 ? nextBits() : (Long) nextBoxed();
        }
        public double следующий_дробное64() {
            checkVersion();
            return table != null && table.keyKind == 3 ? Double.longBitsToDouble(nextBits()) : (Double) nextBoxed();
        }
        public boolean следующий_логическое() {
            checkVersion();
            return table != null && table.keyKind == 4 ? nextBits() != 0 : (Boolean) nextBoxed();
        }
        public float следующий_дробное32() {
            checkVersion();
            return table != null && table.keyKind == 5 ? Float.intBitsToFloat((int)nextBits()) : (Float) nextBoxed();
        }
        public byte следующий_байт() {
            checkVersion();
            return table != null && table.keyKind == 6 ? (byte)nextBits() : (Byte) nextBoxed();
        }
        public short следующий_целое16() {
            checkVersion();
            return table != null && table.keyKind == 7 ? (short)nextBits() : (Short) nextBoxed();
        }
        public char следующий_символ() {
            checkVersion();
            return table != null && table.keyKind == 8 ? (char)nextBits() : (Character) nextBoxed();
        }
    }
    boolean примитивный() { return table != null; }
    boolean совместимыйПримитивныйТип(Множество<?> other) { return table != null && table.sameKinds(other.table); }
    boolean одинаковыеПримитивы(Множество<?> other) { return table.sameEntries(other.table); }
    int хешПримитивов() { return table.hashEntries(); }
    @Override public boolean equals(Object other) {return СтруктурноеРавенство.равны(this,other);}
    @Override public int hashCode() {return СтруктурноеРавенство.хеш(this);}
    @Override public String toString() { return boxed().toString(); }

    @SuppressWarnings("unchecked")
    public boolean добавить_целое32(int key) {
        return table != null && table.keyKind == 1 ? changed(table.put(key, 0)) : добавить((T) Integer.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_целое32(int key) {
        return table != null && table.keyKind == 1 ? table.find(key) >= 0 : содержит((T) Integer.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public boolean удалить_целое32(int key) {
        if (table == null || table.keyKind != 1) return удалить((T) Integer.valueOf(key));
        return changed(table.removeKey(key) >= 0);
    }
    @SuppressWarnings("unchecked")
    public boolean добавить_целое64(long key) {
        return table != null && table.keyKind == 2 ? changed(table.put(key, 0)) : добавить((T) Long.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_целое64(long key) {
        return table != null && table.keyKind == 2 ? table.find(key) >= 0 : содержит((T) Long.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public boolean удалить_целое64(long key) {
        if (table == null || table.keyKind != 2) return удалить((T) Long.valueOf(key));
        return changed(table.removeKey(key) >= 0);
    }
    @SuppressWarnings("unchecked")
    public boolean добавить_дробное64(double key) {
        return table != null && table.keyKind == 3 ? changed(table.put(Double.doubleToRawLongBits(key), 0)) : добавить((T) Double.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_дробное64(double key) {
        return table != null && table.keyKind == 3 ? table.find(Double.doubleToRawLongBits(key)) >= 0 : содержит((T) Double.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public boolean удалить_дробное64(double key) {
        if (table == null || table.keyKind != 3) return удалить((T) Double.valueOf(key));
        return changed(table.removeKey(Double.doubleToRawLongBits(key)) >= 0);
    }
    @SuppressWarnings("unchecked")
    public boolean добавить_логическое(boolean key) {
        return table != null && table.keyKind == 4 ? changed(table.put((key ? 1L : 0L), 0)) : добавить((T) Boolean.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_логическое(boolean key) {
        return table != null && table.keyKind == 4 ? table.find((key ? 1L : 0L)) >= 0 : содержит((T) Boolean.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public boolean удалить_логическое(boolean key) {
        if (table == null || table.keyKind != 4) return удалить((T) Boolean.valueOf(key));
        return changed(table.removeKey((key ? 1L : 0L)) >= 0);
    }
    @SuppressWarnings("unchecked")
    public boolean добавить_дробное32(float key) {
        return table != null && table.keyKind == 5 ? changed(table.put(Float.floatToRawIntBits(key), 0)) : добавить((T) Float.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_дробное32(float key) {
        return table != null && table.keyKind == 5 ? table.find(Float.floatToRawIntBits(key)) >= 0 : содержит((T) Float.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public boolean удалить_дробное32(float key) {
        if (table == null || table.keyKind != 5) return удалить((T) Float.valueOf(key));
        return changed(table.removeKey(Float.floatToRawIntBits(key)) >= 0);
    }
    @SuppressWarnings("unchecked")
    public boolean добавить_байт(byte key) {
        return table != null && table.keyKind == 6 ? changed(table.put(key, 0)) : добавить((T) Byte.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_байт(byte key) {
        return table != null && table.keyKind == 6 ? table.find(key) >= 0 : содержит((T) Byte.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public boolean удалить_байт(byte key) {
        if (table == null || table.keyKind != 6) return удалить((T) Byte.valueOf(key));
        return changed(table.removeKey(key) >= 0);
    }
    @SuppressWarnings("unchecked")
    public boolean добавить_целое16(short key) {
        return table != null && table.keyKind == 7 ? changed(table.put(key, 0)) : добавить((T) Short.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_целое16(short key) {
        return table != null && table.keyKind == 7 ? table.find(key) >= 0 : содержит((T) Short.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public boolean удалить_целое16(short key) {
        if (table == null || table.keyKind != 7) return удалить((T) Short.valueOf(key));
        return changed(table.removeKey(key) >= 0);
    }
    @SuppressWarnings("unchecked")
    public boolean добавить_символ(char key) {
        return table != null && table.keyKind == 8 ? changed(table.put(key, 0)) : добавить((T) Character.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_символ(char key) {
        return table != null && table.keyKind == 8 ? table.find(key) >= 0 : содержит((T) Character.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public boolean удалить_символ(char key) {
        if (table == null || table.keyKind != 8) return удалить((T) Character.valueOf(key));
        return changed(table.removeKey(key) >= 0);
    }
}
