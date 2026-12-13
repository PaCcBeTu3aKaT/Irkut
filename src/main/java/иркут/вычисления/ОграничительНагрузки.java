package иркут.вычисления;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
import java.util.concurrent.Semaphore;
import java.util.function.Supplier;

/**
 * Ограничитель параллельного доступа и частоты операций (токен-ведро / семафор).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.вычисления")
public final class ОграничительНагрузки {
    private final Semaphore semaphore;
    private final long minIntervalNs;
    private long nextAllowedNs;
    private final Object rateLock = new Object();

    private ОграничительНагрузки(Semaphore semaphore, long minIntervalNs) {
        this.semaphore = semaphore;
        this.minIntervalNs = minIntervalNs;
        this.nextAllowedNs = System.nanoTime();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ОграничительНагрузки параллелизм(int макс_одновременных) {
        if (макс_одновременных < 1) {
            throw new IllegalArgumentException("Число разрешений должно быть >= 1: " + макс_одновременных);
        }
        return new ОграничительНагрузки(new Semaphore(макс_одновременных), 0L);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ОграничительНагрузки частота(double операций_в_секунду) {
        if (!Double.isFinite(операций_в_секунду) || операций_в_секунду <= 0.0) {
            throw new IllegalArgumentException("Частота должна быть > 0: " + операций_в_секунду);
        }
        long interval = Math.max(1L, Math.round(1_000_000_000.0 / операций_в_секунду));
        return new ОграничительНагрузки(null, interval);
    }

    public int свободно_разрешений() {
        return semaphore == null ? 1 : semaphore.availablePermits();
    }

    public boolean попытаться_выполнить(Runnable действие) {
        Objects.requireNonNull(действие, "действие");
        if (semaphore != null) {
            if (!semaphore.tryAcquire()) {
                return false;
            }
            try {
                действие.run();
                return true;
            } finally {
                semaphore.release();
            }
        }
        synchronized (rateLock) {
            long now = System.nanoTime();
            if (now < nextAllowedNs) {
                return false;
            }
            nextAllowedNs = now + minIntervalNs;
        }
        действие.run();
        return true;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public <T> T выполнить(Supplier<T> вычисление) {
        Objects.requireNonNull(вычисление, "вычисление");
        if (semaphore != null) {
            try {
                semaphore.acquire();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Ожидание допуска прервано", interrupted);
            }
            try {
                return вычисление.get();
            } finally {
                semaphore.release();
            }
        }
        waitForRateSlot();
        return вычисление.get();
    }

    private void waitForRateSlot() {
        long sleepNs;
        synchronized (rateLock) {
            long now = System.nanoTime();
            if (now >= nextAllowedNs) {
                nextAllowedNs = now + minIntervalNs;
                sleepNs = 0L;
            } else {
                sleepNs = nextAllowedNs - now;
                nextAllowedNs += minIntervalNs;
            }
        }
        if (sleepNs > 0L) {
            try {
                Thread.sleep(sleepNs / 1_000_000L, (int) (sleepNs % 1_000_000L));
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Ожидание квоты частоты прервано", interrupted);
            }
        }
    }
}
