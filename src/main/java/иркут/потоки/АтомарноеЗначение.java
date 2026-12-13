package иркут.потоки;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.UnaryOperator;

/**
 * Потокобезопасная атомарная ячейка значения.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.потоки")
public final class АтомарноеЗначение<T> {
    private final AtomicReference<T> ref;

    public АтомарноеЗначение(T начальное) {
        this.ref = new AtomicReference<>(начальное);
    }

    public T получить() {
        return ref.get();
    }

    public void установить(T новое) {
        ref.set(новое);
    }

    public T обменять(T новое) {
        return ref.getAndSet(новое);
    }

    public boolean сравнить_и_заменить(T ожидаемое, T новое) {
        return ref.compareAndSet(ожидаемое, новое);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public T обновить(UnaryOperator<T> преобразование) {
        Objects.requireNonNull(преобразование, "преобразование");
        return ref.updateAndGet(преобразование);
    }
}
