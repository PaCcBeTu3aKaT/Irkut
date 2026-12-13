package иркут.безопасность;

import иркут.рантайм.IrkutMetadata;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * Потокобезопасный ограничитель частоты запросов по ключам (алгоритм ведра токенов / Token Bucket).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.безопасность")
public final class ОграничительЗапросов {
    private static final class Bucket {
        double tokens;
        long lastNanos;
        Bucket(double tokens, long nowNanos) { this.tokens = tokens; this.lastNanos = nowNanos; }
    }

    private final double ёмкость;
    private final double пополнениеВСек;
    private final LongSupplier часыНано;
    private final ConcurrentHashMap<String, Bucket> корзины = new ConcurrentHashMap<>();

    private ОграничительЗапросов(double ёмкость, double пополнениеВСек, LongSupplier часыНано) {
        if (!Double.isFinite(ёмкость) || ёмкость < 1.0) throw new IllegalArgumentException("Ёмкость должна быть >= 1");
        if (!Double.isFinite(пополнениеВСек) || пополнениеВСек <= 0.0) throw new IllegalArgumentException("Скорость пополнения > 0");
        this.ёмкость = ёмкость;
        this.пополнениеВСек = пополнениеВСек;
        this.часыНано = Objects.requireNonNull(часыНано);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ОграничительЗапросов создать(int ёмкость, double запросовВСекунду) {
        return new ОграничительЗапросов(ёмкость, запросовВСекунду, System::nanoTime);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ОграничительЗапросов с_часами(int ёмкость, double запросовВСекунду, LongSupplier наноЧасы) {
        return new ОграничительЗапросов(ёмкость, запросовВСекунду, наноЧасы);
    }

    public boolean разрешить(String ключ) {
        return разрешить_стоимость(ключ, 1);
    }

    public boolean разрешить_стоимость(String ключ, int стоимость) {
        if (ключ == null || ключ.isBlank()) throw new IllegalArgumentException("Ключ ограничения не может быть пустым");
        if (стоимость <= 0 || стоимость > ёмкость) throw new IllegalArgumentException("Недопустимая стоимость запроса: " + стоимость);
        long now = часыНано.getAsLong();
        Bucket b = корзины.computeIfAbsent(ключ, k -> new Bucket(ёмкость, now));
        synchronized (b) {
            refill(b, now);
            if (b.tokens >= стоимость) {
                b.tokens -= стоимость;
                return true;
            }
            return false;
        }
    }

    public double остаток(String ключ) {
        Bucket b = корзины.get(Objects.requireNonNull(ключ, "ключ"));
        if (b == null) return ёмкость;
        long now = часыНано.getAsLong();
        synchronized (b) {
            refill(b, now);
            return b.tokens;
        }
    }

    public int очистить_устаревших(long возрастМс) {
        if (возрастМс < 0) throw new IllegalArgumentException("Возраст >= 0");
        long cutoff = часыНано.getAsLong() - возрастМс * 1_000_000L;
        int removed = 0;
        Iterator<Map.Entry<String, Bucket>> it = корзины.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Bucket> e = it.next();
            Bucket b = e.getValue();
            synchronized (b) {
                if (b.lastNanos <= cutoff) {
                    it.remove();
                    removed++;
                }
            }
        }
        return removed;
    }

    public int активных_ключей() {
        return корзины.size();
    }

    private void refill(Bucket b, long nowNanos) {
        long elapsed = nowNanos - b.lastNanos;
        if (elapsed > 0) {
            double add = (elapsed / 1_000_000_000.0) * пополнениеВСек;
            b.tokens = Math.min(ёмкость, b.tokens + add);
            b.lastNanos = nowNanos;
        }
    }
}
