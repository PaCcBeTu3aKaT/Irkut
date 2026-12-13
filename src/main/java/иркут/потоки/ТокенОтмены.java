package иркут.потоки;

import иркут.рантайм.IrkutMetadata;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Потокобезопасный токен кооперативной отмены асинхронных операций.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.потоки")
public final class ТокенОтмены {
    private static final ТокенОтмены NONE = new ТокенОтмены();

    private final AtomicBoolean cancelled = new AtomicBoolean(false);
    private final List<Runnable> callbacks = new CopyOnWriteArrayList<>();

    ТокенОтмены() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ТокенОтмены пустой() {
        return NONE;
    }

    public boolean отменён() {
        return cancelled.get();
    }

    public void проверить() {
        if (cancelled.get()) {
            throw new CancellationException("Операция отменена");
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Runnable при_отмене(Runnable действие) {
        Objects.requireNonNull(действие, "действие");
        if (this == NONE) {
            return () -> {};
        }
        if (cancelled.get()) {
            действие.run();
            return () -> {};
        }
        callbacks.add(действие);
        if (cancelled.get() && callbacks.remove(действие)) {
            действие.run();
            return () -> {};
        }
        return () -> callbacks.remove(действие);
    }

    void cancel() {
        if (this == NONE) {
            return;
        }
        if (cancelled.compareAndSet(false, true)) {
            for (Runnable r : callbacks) {
                r.run();
            }
            callbacks.clear();
        }
    }
}
