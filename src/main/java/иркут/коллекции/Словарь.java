package иркут.коллекции;

import java.util.LinkedHashMap;
import java.util.Map;
import иркут.ошибки.НетТакогоКлюча;

public final class Словарь<K,V> {
    private LinkedHashMap<K,V> values;
    private PrimitiveHashTable table;

    public Словарь() { values = new LinkedHashMap<>(); }
    public Словарь(int keyKind, int valueKind) {
        if (keyKind == 3 || keyKind == 5 || valueKind == 0) throw new IllegalArgumentException("Недопустимый тип словаря");
        table = new PrimitiveHashTable(keyKind, valueKind);
    }
    @SuppressWarnings("unchecked")
    private LinkedHashMap<K,V> boxed() {
        if (values == null) {
            var result = new LinkedHashMap<K,V>();
            for (int i = table.head; i >= 0; i = table.next(i))
                result.put((K) PrimitiveHashTable.boxed(table.keyKind, table.keyAt(i)),
                    (V) PrimitiveHashTable.boxed(table.valueKind, table.valueAt(i)));
            values = result;
            table = null;
        }
        return values;
    }
    private boolean matches(int k, int v) { return table != null && table.keyKind == k && table.valueKind == v; }
    private int required(long key) {
        int i = table.find(key);
        if (i < 0) throw new НетТакогоКлюча("Ключ отсутствует: " + PrimitiveHashTable.boxed(table.keyKind, key));
        return i;
    }
    static void проверитьКлюч(Object key) {
        if(key instanceof Список<?> || key instanceof Массив<?> ||
           key instanceof Словарь<?,?> || key instanceof Множество<?> ||
           key instanceof Double || key instanceof Float)
            throw new IllegalArgumentException("Недопустимый изменяемый или дробный ключ словаря");
    }
    Map<K,V> содержимое() {return boxed();}
    public void положить(K key, V value) { проверитьКлюч(key);boxed().put(key, value); }
    public void установить(K key, V value) { проверитьКлюч(key);boxed().put(key, value); }
    public V найти(K key) {return boxed().get(key);}
    public V получить(K key) {
        if (!boxed().containsKey(key)) throw new НетТакогоКлюча("Ключ отсутствует: " + key);
        return boxed().get(key);
    }
    public boolean содержит_ключ(K key) { return boxed().containsKey(key); }
    public V удалить(K key) { return boxed().remove(key); }
    public int размер() { return table != null ? table.size : values.size(); }
    public boolean пустой() { return размер() == 0; }
    public void очистить() { if (table != null) table.clear(); else values.clear(); }
    boolean примитивный() { return table != null; }
    boolean совместимыйПримитивныйТип(Словарь<?,?> other) { return table != null && table.sameKinds(other.table); }
    boolean одинаковыеПримитивы(Словарь<?,?> other) { return table.sameEntries(other.table); }
    int хешПримитивов() { return table.hashEntries(); }
    @Override public boolean equals(Object other) {return СтруктурноеРавенство.равны(this,other);}
    @Override public int hashCode() {return СтруктурноеРавенство.хеш(this);}
    @Override public String toString() { return boxed().toString(); }

    @SuppressWarnings("unchecked")
    public boolean содержит_ключ_целое32(int key) {
        return table != null && table.keyKind == 1 ? table.find(key) >= 0 : содержит_ключ((K) Integer.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public void положить_целое32_целое32(int key, int value) {
        if (matches(1, 1)) table.put(key, value);
        else положить((K) Integer.valueOf(key), (V) Integer.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public int получить_целое32_целое32(int key) {
        return matches(1, 1) ? (int)table.valueAt(required(key)) : (Integer) получить((K) Integer.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Integer найти_целое32_целое32(int key) {
        if (!matches(1, 1)) return (Integer) найти((K) Integer.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Integer.valueOf((int)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Integer удалить_целое32_целое32(int key) {
        if (!matches(1, 1)) return (Integer) удалить((K) Integer.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Integer.valueOf((int)table.valueAt(i));
    }
    public boolean найти_целое32_целое32_присутствует(int key) {
        if (!matches(1, 1)) return найти_целое32_целое32(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое32_целое32_присутствует(int key) {
        if (!matches(1, 1)) return удалить_целое32_целое32(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое32_целое64(int key, long value) {
        if (matches(1, 2)) table.put(key, value);
        else положить((K) Integer.valueOf(key), (V) Long.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public long получить_целое32_целое64(int key) {
        return matches(1, 2) ? table.valueAt(required(key)) : (Long) получить((K) Integer.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Long найти_целое32_целое64(int key) {
        if (!matches(1, 2)) return (Long) найти((K) Integer.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Long.valueOf(table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Long удалить_целое32_целое64(int key) {
        if (!matches(1, 2)) return (Long) удалить((K) Integer.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Long.valueOf(table.valueAt(i));
    }
    public boolean найти_целое32_целое64_присутствует(int key) {
        if (!matches(1, 2)) return найти_целое32_целое64(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое32_целое64_присутствует(int key) {
        if (!matches(1, 2)) return удалить_целое32_целое64(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое32_дробное64(int key, double value) {
        if (matches(1, 3)) table.put(key, Double.doubleToRawLongBits(value));
        else положить((K) Integer.valueOf(key), (V) Double.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public double получить_целое32_дробное64(int key) {
        return matches(1, 3) ? Double.longBitsToDouble(table.valueAt(required(key))) : (Double) получить((K) Integer.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Double найти_целое32_дробное64(int key) {
        if (!matches(1, 3)) return (Double) найти((K) Integer.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Double.valueOf(Double.longBitsToDouble(table.valueAt(i)));
    }
    @SuppressWarnings("unchecked")
    public Double удалить_целое32_дробное64(int key) {
        if (!matches(1, 3)) return (Double) удалить((K) Integer.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Double.valueOf(Double.longBitsToDouble(table.valueAt(i)));
    }
    public boolean найти_целое32_дробное64_присутствует(int key) {
        if (!matches(1, 3)) return найти_целое32_дробное64(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое32_дробное64_присутствует(int key) {
        if (!matches(1, 3)) return удалить_целое32_дробное64(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое32_логическое(int key, boolean value) {
        if (matches(1, 4)) table.put(key, (value ? 1L : 0L));
        else положить((K) Integer.valueOf(key), (V) Boolean.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public boolean получить_целое32_логическое(int key) {
        return matches(1, 4) ? table.valueAt(required(key)) != 0 : (Boolean) получить((K) Integer.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Boolean найти_целое32_логическое(int key) {
        if (!matches(1, 4)) return (Boolean) найти((K) Integer.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Boolean.valueOf(table.valueAt(i) != 0);
    }
    @SuppressWarnings("unchecked")
    public Boolean удалить_целое32_логическое(int key) {
        if (!matches(1, 4)) return (Boolean) удалить((K) Integer.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Boolean.valueOf(table.valueAt(i) != 0);
    }
    public boolean найти_целое32_логическое_присутствует(int key) {
        if (!matches(1, 4)) return найти_целое32_логическое(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое32_логическое_присутствует(int key) {
        if (!matches(1, 4)) return удалить_целое32_логическое(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое32_дробное32(int key, float value) {
        if (matches(1, 5)) table.put(key, Float.floatToRawIntBits(value));
        else положить((K) Integer.valueOf(key), (V) Float.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public float получить_целое32_дробное32(int key) {
        return matches(1, 5) ? Float.intBitsToFloat((int)table.valueAt(required(key))) : (Float) получить((K) Integer.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Float найти_целое32_дробное32(int key) {
        if (!matches(1, 5)) return (Float) найти((K) Integer.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Float.valueOf(Float.intBitsToFloat((int)table.valueAt(i)));
    }
    @SuppressWarnings("unchecked")
    public Float удалить_целое32_дробное32(int key) {
        if (!matches(1, 5)) return (Float) удалить((K) Integer.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Float.valueOf(Float.intBitsToFloat((int)table.valueAt(i)));
    }
    public boolean найти_целое32_дробное32_присутствует(int key) {
        if (!matches(1, 5)) return найти_целое32_дробное32(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое32_дробное32_присутствует(int key) {
        if (!matches(1, 5)) return удалить_целое32_дробное32(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое32_байт(int key, byte value) {
        if (matches(1, 6)) table.put(key, value);
        else положить((K) Integer.valueOf(key), (V) Byte.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public byte получить_целое32_байт(int key) {
        return matches(1, 6) ? (byte)table.valueAt(required(key)) : (Byte) получить((K) Integer.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Byte найти_целое32_байт(int key) {
        if (!matches(1, 6)) return (Byte) найти((K) Integer.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Byte.valueOf((byte)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Byte удалить_целое32_байт(int key) {
        if (!matches(1, 6)) return (Byte) удалить((K) Integer.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Byte.valueOf((byte)table.valueAt(i));
    }
    public boolean найти_целое32_байт_присутствует(int key) {
        if (!matches(1, 6)) return найти_целое32_байт(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое32_байт_присутствует(int key) {
        if (!matches(1, 6)) return удалить_целое32_байт(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое32_целое16(int key, short value) {
        if (matches(1, 7)) table.put(key, value);
        else положить((K) Integer.valueOf(key), (V) Short.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public short получить_целое32_целое16(int key) {
        return matches(1, 7) ? (short)table.valueAt(required(key)) : (Short) получить((K) Integer.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Short найти_целое32_целое16(int key) {
        if (!matches(1, 7)) return (Short) найти((K) Integer.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Short.valueOf((short)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Short удалить_целое32_целое16(int key) {
        if (!matches(1, 7)) return (Short) удалить((K) Integer.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Short.valueOf((short)table.valueAt(i));
    }
    public boolean найти_целое32_целое16_присутствует(int key) {
        if (!matches(1, 7)) return найти_целое32_целое16(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое32_целое16_присутствует(int key) {
        if (!matches(1, 7)) return удалить_целое32_целое16(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое32_символ(int key, char value) {
        if (matches(1, 8)) table.put(key, value);
        else положить((K) Integer.valueOf(key), (V) Character.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public char получить_целое32_символ(int key) {
        return matches(1, 8) ? (char)table.valueAt(required(key)) : (Character) получить((K) Integer.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Character найти_целое32_символ(int key) {
        if (!matches(1, 8)) return (Character) найти((K) Integer.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Character.valueOf((char)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Character удалить_целое32_символ(int key) {
        if (!matches(1, 8)) return (Character) удалить((K) Integer.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Character.valueOf((char)table.valueAt(i));
    }
    public boolean найти_целое32_символ_присутствует(int key) {
        if (!matches(1, 8)) return найти_целое32_символ(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое32_символ_присутствует(int key) {
        if (!matches(1, 8)) return удалить_целое32_символ(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_ключ_целое64(long key) {
        return table != null && table.keyKind == 2 ? table.find(key) >= 0 : содержит_ключ((K) Long.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public void положить_целое64_целое32(long key, int value) {
        if (matches(2, 1)) table.put(key, value);
        else положить((K) Long.valueOf(key), (V) Integer.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public int получить_целое64_целое32(long key) {
        return matches(2, 1) ? (int)table.valueAt(required(key)) : (Integer) получить((K) Long.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Integer найти_целое64_целое32(long key) {
        if (!matches(2, 1)) return (Integer) найти((K) Long.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Integer.valueOf((int)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Integer удалить_целое64_целое32(long key) {
        if (!matches(2, 1)) return (Integer) удалить((K) Long.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Integer.valueOf((int)table.valueAt(i));
    }
    public boolean найти_целое64_целое32_присутствует(long key) {
        if (!matches(2, 1)) return найти_целое64_целое32(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое64_целое32_присутствует(long key) {
        if (!matches(2, 1)) return удалить_целое64_целое32(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое64_целое64(long key, long value) {
        if (matches(2, 2)) table.put(key, value);
        else положить((K) Long.valueOf(key), (V) Long.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public long получить_целое64_целое64(long key) {
        return matches(2, 2) ? table.valueAt(required(key)) : (Long) получить((K) Long.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Long найти_целое64_целое64(long key) {
        if (!matches(2, 2)) return (Long) найти((K) Long.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Long.valueOf(table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Long удалить_целое64_целое64(long key) {
        if (!matches(2, 2)) return (Long) удалить((K) Long.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Long.valueOf(table.valueAt(i));
    }
    public boolean найти_целое64_целое64_присутствует(long key) {
        if (!matches(2, 2)) return найти_целое64_целое64(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое64_целое64_присутствует(long key) {
        if (!matches(2, 2)) return удалить_целое64_целое64(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое64_дробное64(long key, double value) {
        if (matches(2, 3)) table.put(key, Double.doubleToRawLongBits(value));
        else положить((K) Long.valueOf(key), (V) Double.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public double получить_целое64_дробное64(long key) {
        return matches(2, 3) ? Double.longBitsToDouble(table.valueAt(required(key))) : (Double) получить((K) Long.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Double найти_целое64_дробное64(long key) {
        if (!matches(2, 3)) return (Double) найти((K) Long.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Double.valueOf(Double.longBitsToDouble(table.valueAt(i)));
    }
    @SuppressWarnings("unchecked")
    public Double удалить_целое64_дробное64(long key) {
        if (!matches(2, 3)) return (Double) удалить((K) Long.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Double.valueOf(Double.longBitsToDouble(table.valueAt(i)));
    }
    public boolean найти_целое64_дробное64_присутствует(long key) {
        if (!matches(2, 3)) return найти_целое64_дробное64(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое64_дробное64_присутствует(long key) {
        if (!matches(2, 3)) return удалить_целое64_дробное64(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое64_логическое(long key, boolean value) {
        if (matches(2, 4)) table.put(key, (value ? 1L : 0L));
        else положить((K) Long.valueOf(key), (V) Boolean.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public boolean получить_целое64_логическое(long key) {
        return matches(2, 4) ? table.valueAt(required(key)) != 0 : (Boolean) получить((K) Long.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Boolean найти_целое64_логическое(long key) {
        if (!matches(2, 4)) return (Boolean) найти((K) Long.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Boolean.valueOf(table.valueAt(i) != 0);
    }
    @SuppressWarnings("unchecked")
    public Boolean удалить_целое64_логическое(long key) {
        if (!matches(2, 4)) return (Boolean) удалить((K) Long.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Boolean.valueOf(table.valueAt(i) != 0);
    }
    public boolean найти_целое64_логическое_присутствует(long key) {
        if (!matches(2, 4)) return найти_целое64_логическое(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое64_логическое_присутствует(long key) {
        if (!matches(2, 4)) return удалить_целое64_логическое(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое64_дробное32(long key, float value) {
        if (matches(2, 5)) table.put(key, Float.floatToRawIntBits(value));
        else положить((K) Long.valueOf(key), (V) Float.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public float получить_целое64_дробное32(long key) {
        return matches(2, 5) ? Float.intBitsToFloat((int)table.valueAt(required(key))) : (Float) получить((K) Long.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Float найти_целое64_дробное32(long key) {
        if (!matches(2, 5)) return (Float) найти((K) Long.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Float.valueOf(Float.intBitsToFloat((int)table.valueAt(i)));
    }
    @SuppressWarnings("unchecked")
    public Float удалить_целое64_дробное32(long key) {
        if (!matches(2, 5)) return (Float) удалить((K) Long.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Float.valueOf(Float.intBitsToFloat((int)table.valueAt(i)));
    }
    public boolean найти_целое64_дробное32_присутствует(long key) {
        if (!matches(2, 5)) return найти_целое64_дробное32(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое64_дробное32_присутствует(long key) {
        if (!matches(2, 5)) return удалить_целое64_дробное32(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое64_байт(long key, byte value) {
        if (matches(2, 6)) table.put(key, value);
        else положить((K) Long.valueOf(key), (V) Byte.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public byte получить_целое64_байт(long key) {
        return matches(2, 6) ? (byte)table.valueAt(required(key)) : (Byte) получить((K) Long.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Byte найти_целое64_байт(long key) {
        if (!matches(2, 6)) return (Byte) найти((K) Long.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Byte.valueOf((byte)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Byte удалить_целое64_байт(long key) {
        if (!matches(2, 6)) return (Byte) удалить((K) Long.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Byte.valueOf((byte)table.valueAt(i));
    }
    public boolean найти_целое64_байт_присутствует(long key) {
        if (!matches(2, 6)) return найти_целое64_байт(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое64_байт_присутствует(long key) {
        if (!matches(2, 6)) return удалить_целое64_байт(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое64_целое16(long key, short value) {
        if (matches(2, 7)) table.put(key, value);
        else положить((K) Long.valueOf(key), (V) Short.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public short получить_целое64_целое16(long key) {
        return matches(2, 7) ? (short)table.valueAt(required(key)) : (Short) получить((K) Long.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Short найти_целое64_целое16(long key) {
        if (!matches(2, 7)) return (Short) найти((K) Long.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Short.valueOf((short)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Short удалить_целое64_целое16(long key) {
        if (!matches(2, 7)) return (Short) удалить((K) Long.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Short.valueOf((short)table.valueAt(i));
    }
    public boolean найти_целое64_целое16_присутствует(long key) {
        if (!matches(2, 7)) return найти_целое64_целое16(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое64_целое16_присутствует(long key) {
        if (!matches(2, 7)) return удалить_целое64_целое16(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое64_символ(long key, char value) {
        if (matches(2, 8)) table.put(key, value);
        else положить((K) Long.valueOf(key), (V) Character.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public char получить_целое64_символ(long key) {
        return matches(2, 8) ? (char)table.valueAt(required(key)) : (Character) получить((K) Long.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Character найти_целое64_символ(long key) {
        if (!matches(2, 8)) return (Character) найти((K) Long.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Character.valueOf((char)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Character удалить_целое64_символ(long key) {
        if (!matches(2, 8)) return (Character) удалить((K) Long.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Character.valueOf((char)table.valueAt(i));
    }
    public boolean найти_целое64_символ_присутствует(long key) {
        if (!matches(2, 8)) return найти_целое64_символ(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое64_символ_присутствует(long key) {
        if (!matches(2, 8)) return удалить_целое64_символ(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_ключ_логическое(boolean key) {
        return table != null && table.keyKind == 4 ? table.find((key ? 1L : 0L)) >= 0 : содержит_ключ((K) Boolean.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public void положить_логическое_целое32(boolean key, int value) {
        if (matches(4, 1)) table.put((key ? 1L : 0L), value);
        else положить((K) Boolean.valueOf(key), (V) Integer.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public int получить_логическое_целое32(boolean key) {
        return matches(4, 1) ? (int)table.valueAt(required((key ? 1L : 0L))) : (Integer) получить((K) Boolean.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Integer найти_логическое_целое32(boolean key) {
        if (!matches(4, 1)) return (Integer) найти((K) Boolean.valueOf(key));
        int i = table.find((key ? 1L : 0L));
        return i < 0 ? null : Integer.valueOf((int)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Integer удалить_логическое_целое32(boolean key) {
        if (!matches(4, 1)) return (Integer) удалить((K) Boolean.valueOf(key));
        int i = table.removeKey((key ? 1L : 0L));
        return i < 0 ? null : Integer.valueOf((int)table.valueAt(i));
    }
    public boolean найти_логическое_целое32_присутствует(boolean key) {
        if (!matches(4, 1)) return найти_логическое_целое32(key) != null;
        return table.find((key ? 1L : 0L)) >= 0;
    }
    public boolean удалить_логическое_целое32_присутствует(boolean key) {
        if (!matches(4, 1)) return удалить_логическое_целое32(key) != null;
        return table.removeKey((key ? 1L : 0L)) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_логическое_целое64(boolean key, long value) {
        if (matches(4, 2)) table.put((key ? 1L : 0L), value);
        else положить((K) Boolean.valueOf(key), (V) Long.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public long получить_логическое_целое64(boolean key) {
        return matches(4, 2) ? table.valueAt(required((key ? 1L : 0L))) : (Long) получить((K) Boolean.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Long найти_логическое_целое64(boolean key) {
        if (!matches(4, 2)) return (Long) найти((K) Boolean.valueOf(key));
        int i = table.find((key ? 1L : 0L));
        return i < 0 ? null : Long.valueOf(table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Long удалить_логическое_целое64(boolean key) {
        if (!matches(4, 2)) return (Long) удалить((K) Boolean.valueOf(key));
        int i = table.removeKey((key ? 1L : 0L));
        return i < 0 ? null : Long.valueOf(table.valueAt(i));
    }
    public boolean найти_логическое_целое64_присутствует(boolean key) {
        if (!matches(4, 2)) return найти_логическое_целое64(key) != null;
        return table.find((key ? 1L : 0L)) >= 0;
    }
    public boolean удалить_логическое_целое64_присутствует(boolean key) {
        if (!matches(4, 2)) return удалить_логическое_целое64(key) != null;
        return table.removeKey((key ? 1L : 0L)) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_логическое_дробное64(boolean key, double value) {
        if (matches(4, 3)) table.put((key ? 1L : 0L), Double.doubleToRawLongBits(value));
        else положить((K) Boolean.valueOf(key), (V) Double.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public double получить_логическое_дробное64(boolean key) {
        return matches(4, 3) ? Double.longBitsToDouble(table.valueAt(required((key ? 1L : 0L)))) : (Double) получить((K) Boolean.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Double найти_логическое_дробное64(boolean key) {
        if (!matches(4, 3)) return (Double) найти((K) Boolean.valueOf(key));
        int i = table.find((key ? 1L : 0L));
        return i < 0 ? null : Double.valueOf(Double.longBitsToDouble(table.valueAt(i)));
    }
    @SuppressWarnings("unchecked")
    public Double удалить_логическое_дробное64(boolean key) {
        if (!matches(4, 3)) return (Double) удалить((K) Boolean.valueOf(key));
        int i = table.removeKey((key ? 1L : 0L));
        return i < 0 ? null : Double.valueOf(Double.longBitsToDouble(table.valueAt(i)));
    }
    public boolean найти_логическое_дробное64_присутствует(boolean key) {
        if (!matches(4, 3)) return найти_логическое_дробное64(key) != null;
        return table.find((key ? 1L : 0L)) >= 0;
    }
    public boolean удалить_логическое_дробное64_присутствует(boolean key) {
        if (!matches(4, 3)) return удалить_логическое_дробное64(key) != null;
        return table.removeKey((key ? 1L : 0L)) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_логическое_логическое(boolean key, boolean value) {
        if (matches(4, 4)) table.put((key ? 1L : 0L), (value ? 1L : 0L));
        else положить((K) Boolean.valueOf(key), (V) Boolean.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public boolean получить_логическое_логическое(boolean key) {
        return matches(4, 4) ? table.valueAt(required((key ? 1L : 0L))) != 0 : (Boolean) получить((K) Boolean.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Boolean найти_логическое_логическое(boolean key) {
        if (!matches(4, 4)) return (Boolean) найти((K) Boolean.valueOf(key));
        int i = table.find((key ? 1L : 0L));
        return i < 0 ? null : Boolean.valueOf(table.valueAt(i) != 0);
    }
    @SuppressWarnings("unchecked")
    public Boolean удалить_логическое_логическое(boolean key) {
        if (!matches(4, 4)) return (Boolean) удалить((K) Boolean.valueOf(key));
        int i = table.removeKey((key ? 1L : 0L));
        return i < 0 ? null : Boolean.valueOf(table.valueAt(i) != 0);
    }
    public boolean найти_логическое_логическое_присутствует(boolean key) {
        if (!matches(4, 4)) return найти_логическое_логическое(key) != null;
        return table.find((key ? 1L : 0L)) >= 0;
    }
    public boolean удалить_логическое_логическое_присутствует(boolean key) {
        if (!matches(4, 4)) return удалить_логическое_логическое(key) != null;
        return table.removeKey((key ? 1L : 0L)) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_логическое_дробное32(boolean key, float value) {
        if (matches(4, 5)) table.put((key ? 1L : 0L), Float.floatToRawIntBits(value));
        else положить((K) Boolean.valueOf(key), (V) Float.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public float получить_логическое_дробное32(boolean key) {
        return matches(4, 5) ? Float.intBitsToFloat((int)table.valueAt(required((key ? 1L : 0L)))) : (Float) получить((K) Boolean.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Float найти_логическое_дробное32(boolean key) {
        if (!matches(4, 5)) return (Float) найти((K) Boolean.valueOf(key));
        int i = table.find((key ? 1L : 0L));
        return i < 0 ? null : Float.valueOf(Float.intBitsToFloat((int)table.valueAt(i)));
    }
    @SuppressWarnings("unchecked")
    public Float удалить_логическое_дробное32(boolean key) {
        if (!matches(4, 5)) return (Float) удалить((K) Boolean.valueOf(key));
        int i = table.removeKey((key ? 1L : 0L));
        return i < 0 ? null : Float.valueOf(Float.intBitsToFloat((int)table.valueAt(i)));
    }
    public boolean найти_логическое_дробное32_присутствует(boolean key) {
        if (!matches(4, 5)) return найти_логическое_дробное32(key) != null;
        return table.find((key ? 1L : 0L)) >= 0;
    }
    public boolean удалить_логическое_дробное32_присутствует(boolean key) {
        if (!matches(4, 5)) return удалить_логическое_дробное32(key) != null;
        return table.removeKey((key ? 1L : 0L)) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_логическое_байт(boolean key, byte value) {
        if (matches(4, 6)) table.put((key ? 1L : 0L), value);
        else положить((K) Boolean.valueOf(key), (V) Byte.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public byte получить_логическое_байт(boolean key) {
        return matches(4, 6) ? (byte)table.valueAt(required((key ? 1L : 0L))) : (Byte) получить((K) Boolean.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Byte найти_логическое_байт(boolean key) {
        if (!matches(4, 6)) return (Byte) найти((K) Boolean.valueOf(key));
        int i = table.find((key ? 1L : 0L));
        return i < 0 ? null : Byte.valueOf((byte)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Byte удалить_логическое_байт(boolean key) {
        if (!matches(4, 6)) return (Byte) удалить((K) Boolean.valueOf(key));
        int i = table.removeKey((key ? 1L : 0L));
        return i < 0 ? null : Byte.valueOf((byte)table.valueAt(i));
    }
    public boolean найти_логическое_байт_присутствует(boolean key) {
        if (!matches(4, 6)) return найти_логическое_байт(key) != null;
        return table.find((key ? 1L : 0L)) >= 0;
    }
    public boolean удалить_логическое_байт_присутствует(boolean key) {
        if (!matches(4, 6)) return удалить_логическое_байт(key) != null;
        return table.removeKey((key ? 1L : 0L)) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_логическое_целое16(boolean key, short value) {
        if (matches(4, 7)) table.put((key ? 1L : 0L), value);
        else положить((K) Boolean.valueOf(key), (V) Short.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public short получить_логическое_целое16(boolean key) {
        return matches(4, 7) ? (short)table.valueAt(required((key ? 1L : 0L))) : (Short) получить((K) Boolean.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Short найти_логическое_целое16(boolean key) {
        if (!matches(4, 7)) return (Short) найти((K) Boolean.valueOf(key));
        int i = table.find((key ? 1L : 0L));
        return i < 0 ? null : Short.valueOf((short)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Short удалить_логическое_целое16(boolean key) {
        if (!matches(4, 7)) return (Short) удалить((K) Boolean.valueOf(key));
        int i = table.removeKey((key ? 1L : 0L));
        return i < 0 ? null : Short.valueOf((short)table.valueAt(i));
    }
    public boolean найти_логическое_целое16_присутствует(boolean key) {
        if (!matches(4, 7)) return найти_логическое_целое16(key) != null;
        return table.find((key ? 1L : 0L)) >= 0;
    }
    public boolean удалить_логическое_целое16_присутствует(boolean key) {
        if (!matches(4, 7)) return удалить_логическое_целое16(key) != null;
        return table.removeKey((key ? 1L : 0L)) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_логическое_символ(boolean key, char value) {
        if (matches(4, 8)) table.put((key ? 1L : 0L), value);
        else положить((K) Boolean.valueOf(key), (V) Character.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public char получить_логическое_символ(boolean key) {
        return matches(4, 8) ? (char)table.valueAt(required((key ? 1L : 0L))) : (Character) получить((K) Boolean.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Character найти_логическое_символ(boolean key) {
        if (!matches(4, 8)) return (Character) найти((K) Boolean.valueOf(key));
        int i = table.find((key ? 1L : 0L));
        return i < 0 ? null : Character.valueOf((char)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Character удалить_логическое_символ(boolean key) {
        if (!matches(4, 8)) return (Character) удалить((K) Boolean.valueOf(key));
        int i = table.removeKey((key ? 1L : 0L));
        return i < 0 ? null : Character.valueOf((char)table.valueAt(i));
    }
    public boolean найти_логическое_символ_присутствует(boolean key) {
        if (!matches(4, 8)) return найти_логическое_символ(key) != null;
        return table.find((key ? 1L : 0L)) >= 0;
    }
    public boolean удалить_логическое_символ_присутствует(boolean key) {
        if (!matches(4, 8)) return удалить_логическое_символ(key) != null;
        return table.removeKey((key ? 1L : 0L)) >= 0;
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_ключ_байт(byte key) {
        return table != null && table.keyKind == 6 ? table.find(key) >= 0 : содержит_ключ((K) Byte.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public void положить_байт_целое32(byte key, int value) {
        if (matches(6, 1)) table.put(key, value);
        else положить((K) Byte.valueOf(key), (V) Integer.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public int получить_байт_целое32(byte key) {
        return matches(6, 1) ? (int)table.valueAt(required(key)) : (Integer) получить((K) Byte.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Integer найти_байт_целое32(byte key) {
        if (!matches(6, 1)) return (Integer) найти((K) Byte.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Integer.valueOf((int)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Integer удалить_байт_целое32(byte key) {
        if (!matches(6, 1)) return (Integer) удалить((K) Byte.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Integer.valueOf((int)table.valueAt(i));
    }
    public boolean найти_байт_целое32_присутствует(byte key) {
        if (!matches(6, 1)) return найти_байт_целое32(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_байт_целое32_присутствует(byte key) {
        if (!matches(6, 1)) return удалить_байт_целое32(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_байт_целое64(byte key, long value) {
        if (matches(6, 2)) table.put(key, value);
        else положить((K) Byte.valueOf(key), (V) Long.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public long получить_байт_целое64(byte key) {
        return matches(6, 2) ? table.valueAt(required(key)) : (Long) получить((K) Byte.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Long найти_байт_целое64(byte key) {
        if (!matches(6, 2)) return (Long) найти((K) Byte.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Long.valueOf(table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Long удалить_байт_целое64(byte key) {
        if (!matches(6, 2)) return (Long) удалить((K) Byte.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Long.valueOf(table.valueAt(i));
    }
    public boolean найти_байт_целое64_присутствует(byte key) {
        if (!matches(6, 2)) return найти_байт_целое64(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_байт_целое64_присутствует(byte key) {
        if (!matches(6, 2)) return удалить_байт_целое64(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_байт_дробное64(byte key, double value) {
        if (matches(6, 3)) table.put(key, Double.doubleToRawLongBits(value));
        else положить((K) Byte.valueOf(key), (V) Double.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public double получить_байт_дробное64(byte key) {
        return matches(6, 3) ? Double.longBitsToDouble(table.valueAt(required(key))) : (Double) получить((K) Byte.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Double найти_байт_дробное64(byte key) {
        if (!matches(6, 3)) return (Double) найти((K) Byte.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Double.valueOf(Double.longBitsToDouble(table.valueAt(i)));
    }
    @SuppressWarnings("unchecked")
    public Double удалить_байт_дробное64(byte key) {
        if (!matches(6, 3)) return (Double) удалить((K) Byte.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Double.valueOf(Double.longBitsToDouble(table.valueAt(i)));
    }
    public boolean найти_байт_дробное64_присутствует(byte key) {
        if (!matches(6, 3)) return найти_байт_дробное64(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_байт_дробное64_присутствует(byte key) {
        if (!matches(6, 3)) return удалить_байт_дробное64(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_байт_логическое(byte key, boolean value) {
        if (matches(6, 4)) table.put(key, (value ? 1L : 0L));
        else положить((K) Byte.valueOf(key), (V) Boolean.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public boolean получить_байт_логическое(byte key) {
        return matches(6, 4) ? table.valueAt(required(key)) != 0 : (Boolean) получить((K) Byte.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Boolean найти_байт_логическое(byte key) {
        if (!matches(6, 4)) return (Boolean) найти((K) Byte.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Boolean.valueOf(table.valueAt(i) != 0);
    }
    @SuppressWarnings("unchecked")
    public Boolean удалить_байт_логическое(byte key) {
        if (!matches(6, 4)) return (Boolean) удалить((K) Byte.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Boolean.valueOf(table.valueAt(i) != 0);
    }
    public boolean найти_байт_логическое_присутствует(byte key) {
        if (!matches(6, 4)) return найти_байт_логическое(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_байт_логическое_присутствует(byte key) {
        if (!matches(6, 4)) return удалить_байт_логическое(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_байт_дробное32(byte key, float value) {
        if (matches(6, 5)) table.put(key, Float.floatToRawIntBits(value));
        else положить((K) Byte.valueOf(key), (V) Float.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public float получить_байт_дробное32(byte key) {
        return matches(6, 5) ? Float.intBitsToFloat((int)table.valueAt(required(key))) : (Float) получить((K) Byte.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Float найти_байт_дробное32(byte key) {
        if (!matches(6, 5)) return (Float) найти((K) Byte.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Float.valueOf(Float.intBitsToFloat((int)table.valueAt(i)));
    }
    @SuppressWarnings("unchecked")
    public Float удалить_байт_дробное32(byte key) {
        if (!matches(6, 5)) return (Float) удалить((K) Byte.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Float.valueOf(Float.intBitsToFloat((int)table.valueAt(i)));
    }
    public boolean найти_байт_дробное32_присутствует(byte key) {
        if (!matches(6, 5)) return найти_байт_дробное32(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_байт_дробное32_присутствует(byte key) {
        if (!matches(6, 5)) return удалить_байт_дробное32(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_байт_байт(byte key, byte value) {
        if (matches(6, 6)) table.put(key, value);
        else положить((K) Byte.valueOf(key), (V) Byte.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public byte получить_байт_байт(byte key) {
        return matches(6, 6) ? (byte)table.valueAt(required(key)) : (Byte) получить((K) Byte.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Byte найти_байт_байт(byte key) {
        if (!matches(6, 6)) return (Byte) найти((K) Byte.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Byte.valueOf((byte)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Byte удалить_байт_байт(byte key) {
        if (!matches(6, 6)) return (Byte) удалить((K) Byte.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Byte.valueOf((byte)table.valueAt(i));
    }
    public boolean найти_байт_байт_присутствует(byte key) {
        if (!matches(6, 6)) return найти_байт_байт(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_байт_байт_присутствует(byte key) {
        if (!matches(6, 6)) return удалить_байт_байт(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_байт_целое16(byte key, short value) {
        if (matches(6, 7)) table.put(key, value);
        else положить((K) Byte.valueOf(key), (V) Short.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public short получить_байт_целое16(byte key) {
        return matches(6, 7) ? (short)table.valueAt(required(key)) : (Short) получить((K) Byte.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Short найти_байт_целое16(byte key) {
        if (!matches(6, 7)) return (Short) найти((K) Byte.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Short.valueOf((short)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Short удалить_байт_целое16(byte key) {
        if (!matches(6, 7)) return (Short) удалить((K) Byte.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Short.valueOf((short)table.valueAt(i));
    }
    public boolean найти_байт_целое16_присутствует(byte key) {
        if (!matches(6, 7)) return найти_байт_целое16(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_байт_целое16_присутствует(byte key) {
        if (!matches(6, 7)) return удалить_байт_целое16(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_байт_символ(byte key, char value) {
        if (matches(6, 8)) table.put(key, value);
        else положить((K) Byte.valueOf(key), (V) Character.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public char получить_байт_символ(byte key) {
        return matches(6, 8) ? (char)table.valueAt(required(key)) : (Character) получить((K) Byte.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Character найти_байт_символ(byte key) {
        if (!matches(6, 8)) return (Character) найти((K) Byte.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Character.valueOf((char)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Character удалить_байт_символ(byte key) {
        if (!matches(6, 8)) return (Character) удалить((K) Byte.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Character.valueOf((char)table.valueAt(i));
    }
    public boolean найти_байт_символ_присутствует(byte key) {
        if (!matches(6, 8)) return найти_байт_символ(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_байт_символ_присутствует(byte key) {
        if (!matches(6, 8)) return удалить_байт_символ(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_ключ_целое16(short key) {
        return table != null && table.keyKind == 7 ? table.find(key) >= 0 : содержит_ключ((K) Short.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public void положить_целое16_целое32(short key, int value) {
        if (matches(7, 1)) table.put(key, value);
        else положить((K) Short.valueOf(key), (V) Integer.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public int получить_целое16_целое32(short key) {
        return matches(7, 1) ? (int)table.valueAt(required(key)) : (Integer) получить((K) Short.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Integer найти_целое16_целое32(short key) {
        if (!matches(7, 1)) return (Integer) найти((K) Short.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Integer.valueOf((int)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Integer удалить_целое16_целое32(short key) {
        if (!matches(7, 1)) return (Integer) удалить((K) Short.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Integer.valueOf((int)table.valueAt(i));
    }
    public boolean найти_целое16_целое32_присутствует(short key) {
        if (!matches(7, 1)) return найти_целое16_целое32(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое16_целое32_присутствует(short key) {
        if (!matches(7, 1)) return удалить_целое16_целое32(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое16_целое64(short key, long value) {
        if (matches(7, 2)) table.put(key, value);
        else положить((K) Short.valueOf(key), (V) Long.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public long получить_целое16_целое64(short key) {
        return matches(7, 2) ? table.valueAt(required(key)) : (Long) получить((K) Short.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Long найти_целое16_целое64(short key) {
        if (!matches(7, 2)) return (Long) найти((K) Short.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Long.valueOf(table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Long удалить_целое16_целое64(short key) {
        if (!matches(7, 2)) return (Long) удалить((K) Short.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Long.valueOf(table.valueAt(i));
    }
    public boolean найти_целое16_целое64_присутствует(short key) {
        if (!matches(7, 2)) return найти_целое16_целое64(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое16_целое64_присутствует(short key) {
        if (!matches(7, 2)) return удалить_целое16_целое64(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое16_дробное64(short key, double value) {
        if (matches(7, 3)) table.put(key, Double.doubleToRawLongBits(value));
        else положить((K) Short.valueOf(key), (V) Double.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public double получить_целое16_дробное64(short key) {
        return matches(7, 3) ? Double.longBitsToDouble(table.valueAt(required(key))) : (Double) получить((K) Short.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Double найти_целое16_дробное64(short key) {
        if (!matches(7, 3)) return (Double) найти((K) Short.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Double.valueOf(Double.longBitsToDouble(table.valueAt(i)));
    }
    @SuppressWarnings("unchecked")
    public Double удалить_целое16_дробное64(short key) {
        if (!matches(7, 3)) return (Double) удалить((K) Short.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Double.valueOf(Double.longBitsToDouble(table.valueAt(i)));
    }
    public boolean найти_целое16_дробное64_присутствует(short key) {
        if (!matches(7, 3)) return найти_целое16_дробное64(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое16_дробное64_присутствует(short key) {
        if (!matches(7, 3)) return удалить_целое16_дробное64(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое16_логическое(short key, boolean value) {
        if (matches(7, 4)) table.put(key, (value ? 1L : 0L));
        else положить((K) Short.valueOf(key), (V) Boolean.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public boolean получить_целое16_логическое(short key) {
        return matches(7, 4) ? table.valueAt(required(key)) != 0 : (Boolean) получить((K) Short.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Boolean найти_целое16_логическое(short key) {
        if (!matches(7, 4)) return (Boolean) найти((K) Short.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Boolean.valueOf(table.valueAt(i) != 0);
    }
    @SuppressWarnings("unchecked")
    public Boolean удалить_целое16_логическое(short key) {
        if (!matches(7, 4)) return (Boolean) удалить((K) Short.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Boolean.valueOf(table.valueAt(i) != 0);
    }
    public boolean найти_целое16_логическое_присутствует(short key) {
        if (!matches(7, 4)) return найти_целое16_логическое(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое16_логическое_присутствует(short key) {
        if (!matches(7, 4)) return удалить_целое16_логическое(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое16_дробное32(short key, float value) {
        if (matches(7, 5)) table.put(key, Float.floatToRawIntBits(value));
        else положить((K) Short.valueOf(key), (V) Float.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public float получить_целое16_дробное32(short key) {
        return matches(7, 5) ? Float.intBitsToFloat((int)table.valueAt(required(key))) : (Float) получить((K) Short.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Float найти_целое16_дробное32(short key) {
        if (!matches(7, 5)) return (Float) найти((K) Short.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Float.valueOf(Float.intBitsToFloat((int)table.valueAt(i)));
    }
    @SuppressWarnings("unchecked")
    public Float удалить_целое16_дробное32(short key) {
        if (!matches(7, 5)) return (Float) удалить((K) Short.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Float.valueOf(Float.intBitsToFloat((int)table.valueAt(i)));
    }
    public boolean найти_целое16_дробное32_присутствует(short key) {
        if (!matches(7, 5)) return найти_целое16_дробное32(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое16_дробное32_присутствует(short key) {
        if (!matches(7, 5)) return удалить_целое16_дробное32(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое16_байт(short key, byte value) {
        if (matches(7, 6)) table.put(key, value);
        else положить((K) Short.valueOf(key), (V) Byte.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public byte получить_целое16_байт(short key) {
        return matches(7, 6) ? (byte)table.valueAt(required(key)) : (Byte) получить((K) Short.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Byte найти_целое16_байт(short key) {
        if (!matches(7, 6)) return (Byte) найти((K) Short.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Byte.valueOf((byte)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Byte удалить_целое16_байт(short key) {
        if (!matches(7, 6)) return (Byte) удалить((K) Short.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Byte.valueOf((byte)table.valueAt(i));
    }
    public boolean найти_целое16_байт_присутствует(short key) {
        if (!matches(7, 6)) return найти_целое16_байт(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое16_байт_присутствует(short key) {
        if (!matches(7, 6)) return удалить_целое16_байт(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое16_целое16(short key, short value) {
        if (matches(7, 7)) table.put(key, value);
        else положить((K) Short.valueOf(key), (V) Short.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public short получить_целое16_целое16(short key) {
        return matches(7, 7) ? (short)table.valueAt(required(key)) : (Short) получить((K) Short.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Short найти_целое16_целое16(short key) {
        if (!matches(7, 7)) return (Short) найти((K) Short.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Short.valueOf((short)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Short удалить_целое16_целое16(short key) {
        if (!matches(7, 7)) return (Short) удалить((K) Short.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Short.valueOf((short)table.valueAt(i));
    }
    public boolean найти_целое16_целое16_присутствует(short key) {
        if (!matches(7, 7)) return найти_целое16_целое16(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое16_целое16_присутствует(short key) {
        if (!matches(7, 7)) return удалить_целое16_целое16(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_целое16_символ(short key, char value) {
        if (matches(7, 8)) table.put(key, value);
        else положить((K) Short.valueOf(key), (V) Character.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public char получить_целое16_символ(short key) {
        return matches(7, 8) ? (char)table.valueAt(required(key)) : (Character) получить((K) Short.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Character найти_целое16_символ(short key) {
        if (!matches(7, 8)) return (Character) найти((K) Short.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Character.valueOf((char)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Character удалить_целое16_символ(short key) {
        if (!matches(7, 8)) return (Character) удалить((K) Short.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Character.valueOf((char)table.valueAt(i));
    }
    public boolean найти_целое16_символ_присутствует(short key) {
        if (!matches(7, 8)) return найти_целое16_символ(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_целое16_символ_присутствует(short key) {
        if (!matches(7, 8)) return удалить_целое16_символ(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public boolean содержит_ключ_символ(char key) {
        return table != null && table.keyKind == 8 ? table.find(key) >= 0 : содержит_ключ((K) Character.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public void положить_символ_целое32(char key, int value) {
        if (matches(8, 1)) table.put(key, value);
        else положить((K) Character.valueOf(key), (V) Integer.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public int получить_символ_целое32(char key) {
        return matches(8, 1) ? (int)table.valueAt(required(key)) : (Integer) получить((K) Character.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Integer найти_символ_целое32(char key) {
        if (!matches(8, 1)) return (Integer) найти((K) Character.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Integer.valueOf((int)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Integer удалить_символ_целое32(char key) {
        if (!matches(8, 1)) return (Integer) удалить((K) Character.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Integer.valueOf((int)table.valueAt(i));
    }
    public boolean найти_символ_целое32_присутствует(char key) {
        if (!matches(8, 1)) return найти_символ_целое32(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_символ_целое32_присутствует(char key) {
        if (!matches(8, 1)) return удалить_символ_целое32(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_символ_целое64(char key, long value) {
        if (matches(8, 2)) table.put(key, value);
        else положить((K) Character.valueOf(key), (V) Long.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public long получить_символ_целое64(char key) {
        return matches(8, 2) ? table.valueAt(required(key)) : (Long) получить((K) Character.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Long найти_символ_целое64(char key) {
        if (!matches(8, 2)) return (Long) найти((K) Character.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Long.valueOf(table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Long удалить_символ_целое64(char key) {
        if (!matches(8, 2)) return (Long) удалить((K) Character.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Long.valueOf(table.valueAt(i));
    }
    public boolean найти_символ_целое64_присутствует(char key) {
        if (!matches(8, 2)) return найти_символ_целое64(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_символ_целое64_присутствует(char key) {
        if (!matches(8, 2)) return удалить_символ_целое64(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_символ_дробное64(char key, double value) {
        if (matches(8, 3)) table.put(key, Double.doubleToRawLongBits(value));
        else положить((K) Character.valueOf(key), (V) Double.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public double получить_символ_дробное64(char key) {
        return matches(8, 3) ? Double.longBitsToDouble(table.valueAt(required(key))) : (Double) получить((K) Character.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Double найти_символ_дробное64(char key) {
        if (!matches(8, 3)) return (Double) найти((K) Character.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Double.valueOf(Double.longBitsToDouble(table.valueAt(i)));
    }
    @SuppressWarnings("unchecked")
    public Double удалить_символ_дробное64(char key) {
        if (!matches(8, 3)) return (Double) удалить((K) Character.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Double.valueOf(Double.longBitsToDouble(table.valueAt(i)));
    }
    public boolean найти_символ_дробное64_присутствует(char key) {
        if (!matches(8, 3)) return найти_символ_дробное64(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_символ_дробное64_присутствует(char key) {
        if (!matches(8, 3)) return удалить_символ_дробное64(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_символ_логическое(char key, boolean value) {
        if (matches(8, 4)) table.put(key, (value ? 1L : 0L));
        else положить((K) Character.valueOf(key), (V) Boolean.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public boolean получить_символ_логическое(char key) {
        return matches(8, 4) ? table.valueAt(required(key)) != 0 : (Boolean) получить((K) Character.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Boolean найти_символ_логическое(char key) {
        if (!matches(8, 4)) return (Boolean) найти((K) Character.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Boolean.valueOf(table.valueAt(i) != 0);
    }
    @SuppressWarnings("unchecked")
    public Boolean удалить_символ_логическое(char key) {
        if (!matches(8, 4)) return (Boolean) удалить((K) Character.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Boolean.valueOf(table.valueAt(i) != 0);
    }
    public boolean найти_символ_логическое_присутствует(char key) {
        if (!matches(8, 4)) return найти_символ_логическое(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_символ_логическое_присутствует(char key) {
        if (!matches(8, 4)) return удалить_символ_логическое(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_символ_дробное32(char key, float value) {
        if (matches(8, 5)) table.put(key, Float.floatToRawIntBits(value));
        else положить((K) Character.valueOf(key), (V) Float.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public float получить_символ_дробное32(char key) {
        return matches(8, 5) ? Float.intBitsToFloat((int)table.valueAt(required(key))) : (Float) получить((K) Character.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Float найти_символ_дробное32(char key) {
        if (!matches(8, 5)) return (Float) найти((K) Character.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Float.valueOf(Float.intBitsToFloat((int)table.valueAt(i)));
    }
    @SuppressWarnings("unchecked")
    public Float удалить_символ_дробное32(char key) {
        if (!matches(8, 5)) return (Float) удалить((K) Character.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Float.valueOf(Float.intBitsToFloat((int)table.valueAt(i)));
    }
    public boolean найти_символ_дробное32_присутствует(char key) {
        if (!matches(8, 5)) return найти_символ_дробное32(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_символ_дробное32_присутствует(char key) {
        if (!matches(8, 5)) return удалить_символ_дробное32(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_символ_байт(char key, byte value) {
        if (matches(8, 6)) table.put(key, value);
        else положить((K) Character.valueOf(key), (V) Byte.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public byte получить_символ_байт(char key) {
        return matches(8, 6) ? (byte)table.valueAt(required(key)) : (Byte) получить((K) Character.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Byte найти_символ_байт(char key) {
        if (!matches(8, 6)) return (Byte) найти((K) Character.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Byte.valueOf((byte)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Byte удалить_символ_байт(char key) {
        if (!matches(8, 6)) return (Byte) удалить((K) Character.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Byte.valueOf((byte)table.valueAt(i));
    }
    public boolean найти_символ_байт_присутствует(char key) {
        if (!matches(8, 6)) return найти_символ_байт(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_символ_байт_присутствует(char key) {
        if (!matches(8, 6)) return удалить_символ_байт(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_символ_целое16(char key, short value) {
        if (matches(8, 7)) table.put(key, value);
        else положить((K) Character.valueOf(key), (V) Short.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public short получить_символ_целое16(char key) {
        return matches(8, 7) ? (short)table.valueAt(required(key)) : (Short) получить((K) Character.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Short найти_символ_целое16(char key) {
        if (!matches(8, 7)) return (Short) найти((K) Character.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Short.valueOf((short)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Short удалить_символ_целое16(char key) {
        if (!matches(8, 7)) return (Short) удалить((K) Character.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Short.valueOf((short)table.valueAt(i));
    }
    public boolean найти_символ_целое16_присутствует(char key) {
        if (!matches(8, 7)) return найти_символ_целое16(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_символ_целое16_присутствует(char key) {
        if (!matches(8, 7)) return удалить_символ_целое16(key) != null;
        return table.removeKey(key) >= 0;
    }
    @SuppressWarnings("unchecked")
    public void положить_символ_символ(char key, char value) {
        if (matches(8, 8)) table.put(key, value);
        else положить((K) Character.valueOf(key), (V) Character.valueOf(value));
    }
    @SuppressWarnings("unchecked")
    public char получить_символ_символ(char key) {
        return matches(8, 8) ? (char)table.valueAt(required(key)) : (Character) получить((K) Character.valueOf(key));
    }
    @SuppressWarnings("unchecked")
    public Character найти_символ_символ(char key) {
        if (!matches(8, 8)) return (Character) найти((K) Character.valueOf(key));
        int i = table.find(key);
        return i < 0 ? null : Character.valueOf((char)table.valueAt(i));
    }
    @SuppressWarnings("unchecked")
    public Character удалить_символ_символ(char key) {
        if (!matches(8, 8)) return (Character) удалить((K) Character.valueOf(key));
        int i = table.removeKey(key);
        return i < 0 ? null : Character.valueOf((char)table.valueAt(i));
    }
    public boolean найти_символ_символ_присутствует(char key) {
        if (!matches(8, 8)) return найти_символ_символ(key) != null;
        return table.find(key) >= 0;
    }
    public boolean удалить_символ_символ_присутствует(char key) {
        if (!matches(8, 8)) return удалить_символ_символ(key) != null;
        return table.removeKey(key) >= 0;
    }
}
