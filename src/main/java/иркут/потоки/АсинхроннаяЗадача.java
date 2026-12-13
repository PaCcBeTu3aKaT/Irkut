package иркут.потоки;

import иркут.рантайм.IrkutMetadata;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Обёртка над отложенным асинхронным результатом с русскоязычной композицией.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.потоки")
public final class АсинхроннаяЗадача<T> {
    private final CompletableFuture<T> future;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public АсинхроннаяЗадача(CompletableFuture<T> future) {
        this.future = Objects.requireNonNull(future, "future");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static <T> АсинхроннаяЗадача<T> завершённая(T значение) {
        return new АсинхроннаяЗадача<>(CompletableFuture.completedFuture(значение));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static <T> АсинхроннаяЗадача<T> с_ошибкой(Throwable ошибка) {
        Objects.requireNonNull(ошибка, "ошибка");
        return new АсинхроннаяЗадача<>(CompletableFuture.failedFuture(ошибка));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static АсинхроннаяЗадача<Void> все(List<? extends АсинхроннаяЗадача<?>> задачи) {
        Objects.requireNonNull(задачи, "задачи");
        CompletableFuture<?>[] raw = new CompletableFuture<?>[задачи.size()];
        for (int i = 0; i < задачи.size(); i++) {
            raw[i] = Objects.requireNonNull(задачи.get(i), "задача").future;
        }
        return new АсинхроннаяЗадача<>(CompletableFuture.allOf(raw));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static АсинхроннаяЗадача<Object> любая(List<? extends АсинхроннаяЗадача<?>> задачи) {
        Objects.requireNonNull(задачи, "задачи");
        if (задачи.isEmpty()) {
            throw new IllegalArgumentException("Список задач пуст");
        }
        CompletableFuture<?>[] raw = new CompletableFuture<?>[задачи.size()];
        for (int i = 0; i < задачи.size(); i++) {
            raw[i] = Objects.requireNonNull(задачи.get(i), "задача").future;
        }
        return new АсинхроннаяЗадача<>(CompletableFuture.anyOf(raw));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public CompletableFuture<T> как_future() {
        return future;
    }

    public boolean готова() { return future.isDone(); }
    public boolean отменена() { return future.isCancelled(); }
    public boolean с_ошибкой() { return future.isCompletedExceptionally(); }
    public boolean успешна() { return future.isDone() && !future.isCompletedExceptionally(); }

    public boolean отменить() {
        return future.cancel(true);
    }

    public T дождаться() {
        try {
            return future.get();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Ожидание задачи прервано", interrupted);
        } catch (ExecutionException e) {
            throw unwrap(e.getCause());
        }
    }

    public T дождаться(long таймаут_мс) {
        if (таймаут_мс < 0) {
            throw new IllegalArgumentException("Отрицательный таймаут: " + таймаут_мс);
        }
        try {
            return future.get(таймаут_мс, TimeUnit.MILLISECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Ожидание задачи прервано", interrupted);
        } catch (TimeoutException timeout) {
            throw new IllegalStateException("Истекло время ожидания задачи (" + таймаут_мс + " мс)", timeout);
        } catch (ExecutionException e) {
            throw unwrap(e.getCause());
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public <R> АсинхроннаяЗадача<R> затем(Function<? super T, ? extends R> преобразование) {
        Objects.requireNonNull(преобразование, "преобразование");
        return new АсинхроннаяЗадача<>(future.thenApply(преобразование));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public <R> АсинхроннаяЗадача<R> затем_задачу(Function<? super T, ? extends АсинхроннаяЗадача<R>> продолжение) {
        Objects.requireNonNull(продолжение, "продолжение");
        return new АсинхроннаяЗадача<>(future.thenCompose(v -> продолжение.apply(v).как_future()));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public АсинхроннаяЗадача<T> при_успехе(Consumer<? super T> обработчик) {
        Objects.requireNonNull(обработчик, "обработчик");
        return new АсинхроннаяЗадача<>(future.whenComplete((res, err) -> {
            if (err == null) {
                обработчик.accept(res);
            }
        }));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public АсинхроннаяЗадача<T> при_ошибке(Function<Throwable, ? extends T> восстановление) {
        Objects.requireNonNull(восстановление, "восстановление");
        return new АсинхроннаяЗадача<>(future.exceptionally(err -> восстановление.apply(unwrapCause(err))));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public АсинхроннаяЗадача<T> при_завершении(BiConsumer<? super T, ? super Throwable> обработчик) {
        Objects.requireNonNull(обработчик, "обработчик");
        return new АсинхроннаяЗадача<>(future.whenComplete((res, err) -> обработчик.accept(res, err == null ? null : unwrapCause(err))));
    }

    private static Throwable unwrapCause(Throwable t) {
        return (t instanceof CompletionException || t instanceof ExecutionException) && t.getCause() != null ? t.getCause() : t;
    }

    private static RuntimeException unwrap(Throwable cause) {
        if (cause instanceof RuntimeException re) {
            return re;
        }
        if (cause instanceof Error err) {
            throw err;
        }
        return new RuntimeException("Ошибка выполнения асинхронной задачи", cause);
    }
}
