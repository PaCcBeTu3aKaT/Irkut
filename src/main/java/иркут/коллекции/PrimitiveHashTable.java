package иркут.коллекции;

import java.util.Arrays;

final class PrimitiveHashTable {
    final int keyKind, valueKind;
    private Object keys, values;
    private int[] buckets;
    private boolean[] live;
    int size, head = -1;
    private int end, used;
    private boolean strongHash;

    PrimitiveHashTable(int keyKind, int valueKind) {
        if (keyKind < 1 || keyKind > 8 || valueKind < 0 || valueKind > 8)
            throw new IllegalArgumentException("Недопустимый примитивный тип");
        this.keyKind = keyKind;
        this.valueKind = valueKind;
    }
    private static Object allocate(int kind, int size) {
        return switch (kind) {
            case 1, 5 -> new int[size];
            case 2, 3 -> new long[size];
            case 4, 6 -> new byte[size];
            case 7, 8 -> new short[size];
            default -> throw new IllegalArgumentException("Неизвестный тип");
        };
    }
    private static long read(Object array, int kind, int i) {
        return switch (kind) {
            case 1, 5 -> ((int[])array)[i];
            case 2, 3 -> ((long[])array)[i];
            case 4, 6 -> ((byte[])array)[i];
            case 7 -> ((short[])array)[i];
            case 8 -> ((short[])array)[i] & 0xffffL;
            default -> throw new IllegalArgumentException("Неизвестный тип");
        };
    }
    private static void write(Object array, int kind, int i, long bits) {
        switch (kind) {
            case 1, 5 -> ((int[])array)[i] = (int)bits;
            case 2, 3 -> ((long[])array)[i] = bits;
            case 4, 6 -> ((byte[])array)[i] = (byte)bits;
            case 7, 8 -> ((short[])array)[i] = (short)bits;
            default -> throw new IllegalArgumentException("Неизвестный тип");
        }
    }
    private static Object resize(Object array, int kind, int length) {
        return switch (kind) {
            case 1, 5 -> Arrays.copyOf((int[])array, length);
            case 2, 3 -> Arrays.copyOf((long[])array, length);
            case 4, 6 -> Arrays.copyOf((byte[])array, length);
            case 7, 8 -> Arrays.copyOf((short[])array, length);
            default -> throw new IllegalArgumentException("Неизвестный тип");
        };
    }
    private int capacity;
    long keyAt(int i) { return read(keys, keyKind, i); }
    long valueAt(int i) { return read(values, valueKind, i); }
    private void keyAt(int i, long bits) { write(keys, keyKind, i, bits); }
    private void valueAt(int i, long bits) { write(values, valueKind, i, bits); }
    private void initialize() {
        Object newKeys = allocate(keyKind, 8);
        Object newValues = valueKind == 0 ? null : allocate(valueKind, 8);
        int[] newBuckets = new int[16];
        keys = newKeys;
        values = newValues;
        buckets = newBuckets;
        capacity = 8;
    }
    private static int start(long h, int mask, boolean strong) {
        if (!strong) return (int)((h * 0x9e3779b97f4a7c15L) >>> (32 + Integer.numberOfLeadingZeros(mask)));
        h = (h ^ (h >>> 33)) * 0xff51afd7ed558ccdL;
        h = (h ^ (h >>> 33)) * 0xc4ceb9fe1a85ec53L;
        return (int)(h ^ (h >>> 33)) & mask;
    }
    private int start(long h, int mask) { return start(h, mask, strongHash); }
    private int locate(long key) {
        long canonical = normalized(keyKind, key);
        return locateNormalized(canonical, start(canonical, buckets.length - 1));
    }
    private int locateNormalized(long key, int first) {
        if (keyKind == 2) return locateLong((long[])keys, key, first);
        if (keyKind == 1) return locateInt((int[])keys, (int)key, first);
        return locateOther(key, first);
    }
    private int locateLong(long[] data, long key, int first) {
        int[] slots = buckets;
        int mask = slots.length - 1;
        int deleted = -1;
        for (int i = first; ; i = (i + 1) & mask) {
            int entry = slots[i];
            if (entry == 0) return ~(deleted < 0 ? i : deleted);
            if (entry < 0) {
                if (deleted < 0) deleted = i;
            } else if (data[entry - 1] == key) return i;
        }
    }
    private int locateInt(int[] data, int key, int first) {
        int[] slots = buckets;
        int mask = slots.length - 1;
        int deleted = -1;
        for (int i = first; ; i = (i + 1) & mask) {
            int entry = slots[i];
            if (entry == 0) return ~(deleted < 0 ? i : deleted);
            if (entry < 0) {
                if (deleted < 0) deleted = i;
            } else if (data[entry - 1] == key) return i;
        }
    }
    private int locateOther(long key, int first) {
        int[] slots = buckets;
        int mask = slots.length - 1;
        int deleted = -1;
        for (int i = first; ; i = (i + 1) & mask) {
            int entry = slots[i];
            if (entry == 0) return ~(deleted < 0 ? i : deleted);
            if (entry < 0) {
                if (deleted < 0) deleted = i;
            } else if (normalized(keyKind, keyAt(entry - 1)) == key) return i;
        }
    }
    private static int loadLimit(int bucketCapacity) {
        return bucketCapacity - (bucketCapacity >>> 2);
    }
    int find(long key) {
        if (size == 0) return -1;
        int slot = locate(key);
        return slot < 0 ? -1 : buckets[slot] - 1;
    }
    boolean put(long key, long value) {
        if (buckets == null) initialize();
        long canonical = normalized(keyKind, key);
        int mask = buckets.length - 1;
        int first = start(canonical, mask);
        int slot = locateNormalized(canonical, first);
        if (slot >= 0) {
            if (values != null) valueAt(buckets[slot] - 1, value);
            return false;
        }
        boolean upgrade = !strongHash && (((~slot) - first) & mask) > 32;
        if ((upgrade || used >= loadLimit(buckets.length) || end == capacity) && prepareInsert(upgrade)) {
            slot = locateNormalized(canonical, start(canonical, buckets.length - 1));
        }
        slot = ~slot;
        int entry = end++;
        if (buckets[slot] == 0) used++;
        buckets[slot] = entry + 1;
        keyAt(entry, key);
        if (values != null) valueAt(entry, value);
        if (live != null) live[entry] = true;
        if (size++ == 0) head = entry;
        return true;
    }
    private boolean prepareInsert(boolean upgrade) {
        int bucketCapacity = buckets.length;
        boolean bucketFull = used >= loadLimit(bucketCapacity);
        boolean rebuild = upgrade || bucketFull || (end == capacity && end != size);
        if (rebuild) {
            if (bucketFull && size >= bucketCapacity / 2) {
                if (bucketCapacity >= (1 << 29)) throw new OutOfMemoryError("Хеш-таблица слишком велика");
                bucketCapacity *= 2;
            }
            rehash(bucketCapacity, strongHash || upgrade);
        }
        if (end == capacity) {
            if (end >= (1 << 29)) throw new OutOfMemoryError("Хеш-таблица слишком велика");
            int next = end * 2;
            Object newKeys = resize(keys, keyKind, next);
            Object newValues = values == null ? null : resize(values, valueKind, next);
            boolean[] newLive = live == null ? null : Arrays.copyOf(live, next);
            keys = newKeys;
            values = newValues;
            live = newLive;
            capacity = next;
        }
        return rebuild;
    }
    private void rehash(int capacity, boolean strong) {
        int[] newBuckets = new int[capacity];
        if (end != size) {
            int to = 0;
            for (int from = head; from >= 0 && from < end; from++) {
                if (!live[from]) continue;
                keyAt(to, keyAt(from));
                if (values != null) valueAt(to, valueAt(from));
                to++;
            }
            live = null;
            end = size;
            head = size == 0 ? -1 : 0;
        }
        int mask = capacity - 1;
        rebuild:
        while (true) {
            for (int entry = 0; entry < end; entry++) {
                int first = start(normalized(keyKind, keyAt(entry)), mask, strong);
                int slot = first;
                while (newBuckets[slot] != 0) {
                    slot = (slot + 1) & mask;
                    if (!strong && ((slot - first) & mask) > 32) {
                        strong = true;
                        Arrays.fill(newBuckets, 0);
                        continue rebuild;
                    }
                }
                newBuckets[slot] = entry + 1;
            }
            break;
        }
        buckets = newBuckets;
        used = size;
        strongHash = strong;
    }
    int removeKey(long key) {
        if (size == 0) return -1;
        int slot = locate(key);
        if (slot < 0) return -1;
        int i = buckets[slot] - 1;
        if (live == null && size > 1) {
            boolean[] flags = new boolean[capacity];
            Arrays.fill(flags, 0, end, true);
            live = flags;
        }
        buckets[slot] = -1;
        if (live != null) live[i] = false;
        if (--size == 0) clear();
        else if (head == i) head = next(i);
        return i;
    }
    void clear() {
        if (buckets != null) Arrays.fill(buckets, 0);
        size = used = end = 0;
        head = -1;
        live = null;
        strongHash = false;
    }
    int next(int index) {
        if (live == null) return index + 1 < end ? index + 1 : -1;
        for (int i = index + 1; i < end; i++) if (live[i]) return i;
        return -1;
    }
    boolean sameKinds(PrimitiveHashTable other) {
        return other != null && keyKind == other.keyKind && valueKind == other.valueKind;
    }
    boolean sameEntries(PrimitiveHashTable other) {
        if (size != other.size) return false;
        for (int i = head; i >= 0; i = next(i)) {
            int j = other.find(keyAt(i));
            if (j < 0 || (valueKind != 0 && normalized(valueKind, valueAt(i)) != normalized(valueKind, other.valueAt(j)))) return false;
        }
        return true;
    }
    private static long normalized(int kind, long bits) {
        return switch (kind) {
            case 3 -> Double.doubleToLongBits(Double.longBitsToDouble(bits));
            case 5 -> Float.floatToIntBits(Float.intBitsToFloat((int)bits));
            default -> bits;
        };
    }
    private static int hash(int kind, long bits) {
        return switch (kind) {
            case 2 -> Long.hashCode(bits);
            case 3 -> Double.hashCode(Double.longBitsToDouble(bits));
            case 4 -> Boolean.hashCode(bits != 0);
            case 5 -> Float.hashCode(Float.intBitsToFloat((int)bits));
            default -> (int)bits;
        };
    }
    int hashEntries() {
        int result = 0;
        for (int i = head; i >= 0; i = next(i))
            result += hash(keyKind, keyAt(i)) ^ (valueKind == 0 ? 0 : hash(valueKind, valueAt(i)));
        return result;
    }
    static Object boxed(int kind, long bits) {
        return switch(kind) {
            case 1 -> Integer.valueOf((int)bits);
            case 2 -> Long.valueOf(bits);
            case 3 -> Double.valueOf(Double.longBitsToDouble(bits));
            case 4 -> Boolean.valueOf(bits != 0);
            case 5 -> Float.valueOf(Float.intBitsToFloat((int)bits));
            case 6 -> Byte.valueOf((byte)bits);
            case 7 -> Short.valueOf((short)bits);
            case 8 -> Character.valueOf((char)bits);
            default -> throw new IllegalArgumentException("Неизвестный тип");
        };
    }
}
