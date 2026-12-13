package иркут.вычисления;

import иркут.рантайм.IrkutMetadata;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Потокобезопасный LRU-кэш вычислений с ограничением ёмкости и счётчиками попаданий/промахов.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.вычисления")
public final class КэшВычислений<K, V> {
    private final int capacity;
    private final long ttlMillis;
    private final Map<K, Запись<V>> entries;
    private long hits;
    private long misses;

    private record Запись<V>(V value, long expiresAtMs) {}

    public КэшВычислений(int макс_записей) {
        this(макс_записей, 0L);
    }

    public КэшВычислений(int макс_записей, long время_жизни_мс) {
        if (макс_записей < 1) {
            throw new IllegalArgumentException("Максимум записей >= 1: " + макс_записей);
        }
        if (время_жизни_мс < 0) {
            throw new IllegalArgumentException("TTL >= 0: " + время_жизни_мс);
        }
        this.capacity = макс_записей;
        this.ttlMillis = время_жизни_мс;
        this.entries = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, Запись<V>> eldest) {
                return size() > capacity;
            }
        };
    }

    public synchronized int размер() { return entries.size(); }
    public synchronized long попадания() { return hits; }
    public synchronized long промахи() { return misses; }

    public synchronized V найти(K ключ) {
        Objects.requireNonNull(ключ, "ключ");
        Запись<V> e = entries.get(ключ);
        if (e == null) {
            misses++;
            return null;
        }
        if (e.expiresAtMs > 0L && System.currentTimeMillis() > e.expiresAtMs) {
            entries.remove(ключ);
            misses++;
            return null;
        }
        hits++;
        return e.value;
    }

    public synchronized V получить_или_вычислить(K ключ, Function<? super K, ? extends V> вычисление) {
        Objects.requireNonNull(ключ, "ключ");
        Objects.requireNonNull(вычисление, "вычисление");
        Запись<V> e = entries.get(ключ);
        long now = ttlMillis > 0L ? System.currentTimeMillis() : 0L;
        if (e != null && (e.expiresAtMs == 0L || now <= e.expiresAtMs)) {
            hits++;
            return e.value;
        }
        misses++;
        V computed = вычисление.apply(ключ);
        long exp = ttlMillis > 0L ? System.currentTimeMillis() + ttlMillis : 0L;
        entries.put(ключ, new Запись<>(computed, exp));
        return computed;
    }

    public synchronized boolean удалить(K ключ) {
        Objects.requireNonNull(ключ, "ключ");
        return entries.remove(ключ) != null;
    }

    public synchronized void очистить() {
        entries.clear();
    }
}
