package иркут.события;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Дескриптор активной подписки на события с возможностью отмены и закрытия через {@code использовать}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.события")
public final class ПодпискаСобытий implements AutoCloseable {
    private final AtomicBoolean active = new AtomicBoolean(true);
    private final Runnable onUnsubscribe;

    public ПодпискаСобытий(Runnable при_отписке) {
        this.onUnsubscribe = Objects.requireNonNull(при_отписке, "при_отписке");
    }

    public boolean активна() {
        return active.get();
    }

    public void отписаться() {
        if (active.compareAndSet(true, false)) {
            onUnsubscribe.run();
        }
    }

    public void закрыть() {
        close();
    }

    @Override
    public void close() {
        отписаться();
    }
}
