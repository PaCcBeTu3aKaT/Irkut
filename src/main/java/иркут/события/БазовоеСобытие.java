package иркут.события;

import иркут.рантайм.IrkutMetadata;

/**
 * Базовый класс события с отметкой времени, источником и опциональной отменой.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.события")
public abstract class БазовоеСобытие implements Событие {
    private final long timestampMillis = System.currentTimeMillis();
    private final Object source;
    private final boolean cancelable;
    private boolean canceled;

    protected БазовоеСобытие() {
        this(null, false);
    }

    protected БазовоеСобытие(boolean отменяемое) {
        this(null, отменяемое);
    }

    protected БазовоеСобытие(Object источник, boolean отменяемое) {
        this.source = источник;
        this.cancelable = отменяемое;
    }

    public final long время_создания() { return timestampMillis; }
    public final Object источник() { return source; }

    @Override
    public final boolean отменяемое() { return cancelable; }

    @Override
    public final boolean отменено() { return canceled; }

    @Override
    public final void отменить() {
        if (!cancelable) {
            throw new IllegalStateException("Данное событие нельзя отменить: " + getClass().getSimpleName());
        }
        this.canceled = true;
    }
}
