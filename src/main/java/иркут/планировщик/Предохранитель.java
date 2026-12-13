package иркут.планировщик;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Потокобезопасный предохранитель (Circuit Breaker) для защиты от каскадных отказов.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.планировщик")
public final class Предохранитель {
    private final int failureThreshold;
    private final long openDurationMs;
    private final int halfOpenSuccessNeeded;

    private СостояниеПредохранителя state = СостояниеПредохранителя.ЗАМКНУТ;
    private int consecutiveFailures;
    private int halfOpenSuccesses;
    private long openedAtMs;

    public Предохранитель(int порог_ошибок, long пауза_восстановления_мс, int пробных_успехов) {
        if (порог_ошибок < 1 || пауза_восстановления_мс < 0 || пробных_успехов < 1) {
            throw new IllegalArgumentException("Некорректные параметры предохранителя");
        }
        this.failureThreshold = порог_ошибок;
        this.openDurationMs = пауза_восстановления_мс;
        this.halfOpenSuccessNeeded = пробных_успехов;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public synchronized СостояниеПредохранителя состояние() {
        checkRecoveryLocked();
        return state;
    }

    public synchronized int количество_сбоев() {
        return consecutiveFailures;
    }

    public synchronized void сбросить() {
        state = СостояниеПредохранителя.ЗАМКНУТ;
        consecutiveFailures = 0;
        halfOpenSuccesses = 0;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public <T> T выполнить(Supplier<T> операция) {
        Objects.requireNonNull(операция, "операция");
        synchronized (this) {
            checkRecoveryLocked();
            if (state == СостояниеПредохранителя.РАЗОМКНУТ) {
                throw new IllegalStateException("Предохранитель разомкнут: вызов отклонён");
            }
        }
        try {
            T result = операция.get();
            onSuccess();
            return result;
        } catch (Throwable err) {
            onFailure();
            throw err;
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

    private synchronized void checkRecoveryLocked() {
        if (state == СостояниеПредохранителя.РАЗОМКНУТ) {
            if (System.currentTimeMillis() - openedAtMs >= openDurationMs) {
                state = СостояниеПредохранителя.ПОЛУОТКРЫТ;
                halfOpenSuccesses = 0;
            }
        }
    }

    private synchronized void onSuccess() {
        if (state == СостояниеПредохранителя.ПОЛУОТКРЫТ) {
            halfOpenSuccesses++;
            if (halfOpenSuccesses >= halfOpenSuccessNeeded) {
                state = СостояниеПредохранителя.ЗАМКНУТ;
                consecutiveFailures = 0;
                halfOpenSuccesses = 0;
            }
        } else {
            consecutiveFailures = 0;
        }
    }

    private synchronized void onFailure() {
        if (state == СостояниеПредохранителя.ПОЛУОТКРЫТ) {
            state = СостояниеПредохранителя.РАЗОМКНУТ;
            openedAtMs = System.currentTimeMillis();
            halfOpenSuccesses = 0;
            return;
        }
        consecutiveFailures++;
        if (consecutiveFailures >= failureThreshold) {
            state = СостояниеПредохранителя.РАЗОМКНУТ;
            openedAtMs = System.currentTimeMillis();
        }
    }
}
