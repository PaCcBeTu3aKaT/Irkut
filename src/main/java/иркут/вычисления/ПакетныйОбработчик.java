package иркут.вычисления;

import иркут.потоки.АсинхроннаяЗадача;
import иркут.потоки.ИсполнительЗадач;
import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/**
 * Накопительный пакетный обработчик: группирует элементы в пачки и обрабатывает их единым вызовом.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.вычисления")
public final class ПакетныйОбработчик<T, R> implements AutoCloseable {
    private record Заявка<T, R>(T item, CompletableFuture<R> promise) {}

    private final int maxBatchSize;
    private final Function<List<T>, List<R>> processor;
    private final ИсполнительЗадач executor;
    private final List<Заявка<T, R>> buffer = new ArrayList<>();
    private boolean closed;

    public ПакетныйОбработчик(
            int размер_пакета,
            ИсполнительЗадач исполнитель,
            Function<List<T>, List<R>> обработчик) {
        if (размер_пакета < 1) {
            throw new IllegalArgumentException("Размер пакета должен быть >= 1: " + размер_пакета);
        }
        this.maxBatchSize = размер_пакета;
        this.executor = Objects.requireNonNull(исполнитель, "исполнитель");
        this.processor = Objects.requireNonNull(обработчик, "обработчик");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public synchronized АсинхроннаяЗадача<R> добавить(T элемент) {
        if (closed) {
            throw new IllegalStateException("Пакетный обработчик закрыт");
        }
        Objects.requireNonNull(элемент, "элемент");
        CompletableFuture<R> promise = new CompletableFuture<>();
        buffer.add(new Заявка<>(элемент, promise));
        if (buffer.size() >= maxBatchSize) {
            dispatchLocked();
        }
        return new АсинхроннаяЗадача<>(promise);
    }

    public synchronized int в_очереди() {
        return buffer.size();
    }

    public synchronized void сбросить() {
        if (!buffer.isEmpty()) {
            dispatchLocked();
        }
    }

    private void dispatchLocked() {
        List<Заявка<T, R>> batch = new ArrayList<>(buffer);
        buffer.clear();
        List<T> items = new ArrayList<>(batch.size());
        for (Заявка<T, R> z : batch) items.add(z.item);

        executor.запустить(() -> {
            try {
                List<R> results = processor.apply(List.copyOf(items));
                if (results == null || results.size() != batch.size()) {
                    throw new IllegalStateException("Пакетный обработчик вернул неверное число результатов");
                }
                for (int i = 0; i < batch.size(); i++) {
                    batch.get(i).promise.complete(results.get(i));
                }
            } catch (Throwable err) {
                for (Заявка<T, R> z : batch) {
                    z.promise.completeExceptionally(err);
                }
            }
        });
    }

    public void закрыть() {
        close();
    }

    @Override
    public synchronized void close() {
        if (!closed) {
            closed = true;
            if (!buffer.isEmpty()) {
                dispatchLocked();
            }
        }
    }
}
