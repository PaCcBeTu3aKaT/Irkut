package иркут.планировщик;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Политика повторного выполнения операций с настраиваемой экспоненциальной задержкой и отбором ошибок.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.планировщик")
public final class ПолитикаПовторов {
    @FunctionalInterface
    public interface Операция<T> {
        T выполнить() throws Exception;
    }

    private int maxAttempts = 3;
    private long initialDelayMs = 50L;
    private double multiplier = 2.0;
    private long maxDelayMs = 5000L;
    private Predicate<Throwable> retryPredicate = err -> true;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПолитикаПовторов создать() {
        return new ПолитикаПовторов();
    }

    public int попыток() { return maxAttempts; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПолитикаПовторов попыток(int количество) {
        if (количество < 1) {
            throw new IllegalArgumentException("Число попыток >= 1: " + количество);
        }
        this.maxAttempts = количество;
        return this;
    }

    public long начальная_задержка_мс() { return initialDelayMs; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПолитикаПовторов задержка_мс(long начальная_мс, double множитель, long максимум_мс) {
        if (начальная_мс < 0 || максимум_мс < начальная_мс || !Double.isFinite(множитель) || множитель < 1.0) {
            throw new IllegalArgumentException("Некорректные параметры задержки");
        }
        this.initialDelayMs = начальная_мс;
        this.multiplier = множитель;
        this.maxDelayMs = максимум_мс;
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ПолитикаПовторов повторять_при(Predicate<Throwable> условие) {
        this.retryPredicate = Objects.requireNonNull(условие, "условие");
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public <T> T выполнить(Supplier<T> операция) {
        Objects.requireNonNull(операция, "операция");
        try {
            return выполнить_проверяемо(операция::get);
        } catch (RuntimeException re) {
            throw re;
        } catch (Exception e) {
            throw new IllegalStateException("Сбой при повторном выполнении", e);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public <T> T выполнить_проверяемо(Операция<T> операция) throws Exception {
        Objects.requireNonNull(операция, "операция");
        long delay = initialDelayMs;
        for (int attempt = 1; ; attempt++) {
            try {
                return операция.выполнить();
            } catch (Throwable err) {
                if (attempt >= maxAttempts || !retryPredicate.test(err)) {
                    if (err instanceof Exception ex) throw ex;
                    if (err instanceof Error e) throw e;
                    throw new IllegalStateException(err);
                }
                if (delay > 0L) {
                    try {
                        Thread.sleep(delay);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException("Ожидание повтора прервано", ie);
                    }
                    delay = Math.min(maxDelayMs, Math.round(delay * multiplier));
                }
            }
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void выполнить_действие(Runnable действие) {
        Objects.requireNonNull(действие, "действие");
        выполнить(() -> {
            действие.run();
            return null;
        });
    }
}
