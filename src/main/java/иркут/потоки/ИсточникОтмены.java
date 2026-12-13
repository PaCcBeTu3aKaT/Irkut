package иркут.потоки;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * Владелец {@link ТокенОтмены}, управляющий моментом и таймером отмены.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.потоки")
public final class ИсточникОтмены implements AutoCloseable {
    private static final ScheduledExecutorService TIMER = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "irkut-cancel-timer");
        t.setDaemon(true);
        return t;
    });

    private final ТокенОтмены token = new ТокенОтмены();
    private volatile ScheduledFuture<?> scheduled;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТокенОтмены токен() {
        return token;
    }

    public boolean отменён() {
        return token.отменён();
    }

    public void отменить() {
        ScheduledFuture<?> future = scheduled;
        if (future != null) {
            future.cancel(false);
            scheduled = null;
        }
        token.cancel();
    }

    public void отменить_через(long миллисекунд) {
        if (миллисекунд < 0) {
            throw new IllegalArgumentException("Отрицательная задержка отмены: " + миллисекунд);
        }
        if (token.отменён()) {
            return;
        }
        if (миллисекунд == 0) {
            отменить();
            return;
        }
        ScheduledFuture<?> prev = scheduled;
        if (prev != null) {
            prev.cancel(false);
        }
        scheduled = TIMER.schedule(this::отменить, миллисекунд, TimeUnit.MILLISECONDS);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ИсточникОтмены связанный(ТокенОтмены родитель) {
        Objects.requireNonNull(родитель, "родитель");
        ИсточникОтмены child = new ИсточникОтмены();
        родитель.при_отмене(child::отменить);
        return child;
    }

    public void закрыть() {
        close();
    }

    @Override
    public void close() {
        отменить();
    }
}
