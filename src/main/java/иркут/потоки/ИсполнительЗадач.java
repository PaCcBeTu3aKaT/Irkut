package иркут.потоки;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * Управляемый пул потоков (включая виртуальные потоки JDK 27) и планировщик отложенных задач.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.потоки")
public final class ИсполнительЗадач implements AutoCloseable {
    private final ExecutorService executor;
    private volatile ScheduledExecutorService scheduler;
    private volatile boolean closed;

    private ИсполнительЗадач(ExecutorService executor) {
        this.executor = Objects.requireNonNull(executor);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ИсполнительЗадач виртуальные() {
        return new ИсполнительЗадач(Executors.newVirtualThreadPerTaskExecutor());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ИсполнительЗадач фиксированный(int потоки) {
        if (потоки < 1) {
            throw new IllegalArgumentException("Число потоков должно быть >= 1: " + потоки);
        }
        return new ИсполнительЗадач(Executors.newFixedThreadPool(потоки));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ИсполнительЗадач однопоточный() {
        return new ИсполнительЗадач(Executors.newSingleThreadExecutor());
    }

    public boolean закрыт() {
        return closed || executor.isShutdown();
    }

    private void ensureOpen() {
        if (закрыт()) {
            throw new IllegalStateException("Исполнитель задач остановлен");
        }
    }

    private synchronized ScheduledExecutorService ensureScheduler() {
        ensureOpen();
        if (scheduler == null) {
            scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "irkut-executor-scheduler");
                t.setDaemon(true);
                return t;
            });
        }
        return scheduler;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public АсинхроннаяЗадача<Void> запустить(Runnable задача) {
        Objects.requireNonNull(задача, "задача");
        ensureOpen();
        return new АсинхроннаяЗадача<>(CompletableFuture.runAsync(задача, executor));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public <T> АсинхроннаяЗадача<T> вычислить(Supplier<T> вычисление) {
        Objects.requireNonNull(вычисление, "вычисление");
        ensureOpen();
        return new АсинхроннаяЗадача<>(CompletableFuture.supplyAsync(вычисление, executor));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public <T> АсинхроннаяЗадача<T> вычислить(ТокенОтмены токен, Supplier<T> вычисление) {
        Objects.requireNonNull(токен, "токен");
        Objects.requireNonNull(вычисление, "вычисление");
        ensureOpen();
        CompletableFuture<T> future = CompletableFuture.supplyAsync(() -> {
            токен.проверить();
            T res = вычисление.get();
            токен.проверить();
            return res;
        }, executor);
        токен.при_отмене(() -> future.cancel(true));
        return new АсинхроннаяЗадача<>(future);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public АсинхроннаяЗадача<Void> через(long задержка_мс, Runnable задача) {
        if (задержка_мс < 0) {
            throw new IllegalArgumentException("Отрицательная задержка: " + задержка_мс);
        }
        Objects.requireNonNull(задача, "задача");
        ScheduledExecutorService sched = ensureScheduler();
        CompletableFuture<Void> promise = new CompletableFuture<>();
        sched.schedule(() -> {
            if (закрыт()) {
                promise.cancel(false);
                return;
            }
            executor.execute(() -> {
                try {
                    задача.run();
                    promise.complete(null);
                } catch (Throwable e) {
                    promise.completeExceptionally(e);
                }
            });
        }, задержка_мс, TimeUnit.MILLISECONDS);
        return new АсинхроннаяЗадача<>(promise);
    }

    public static void спать(long миллисекунд) {
        if (миллисекунд < 0) {
            throw new IllegalArgumentException("Отрицательная пауза: " + миллисекунд);
        }
        try {
            Thread.sleep(миллисекунд);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Сон потока прерван", interrupted);
        }
    }

    public void остановить() {
        closed = true;
        if (scheduler != null) {
            scheduler.shutdown();
        }
        executor.shutdown();
    }

    public boolean ожидать_завершения(long таймаут_мс) {
        if (таймаут_мс < 0) {
            throw new IllegalArgumentException("Отрицательный таймаут: " + таймаут_мс);
        }
        try {
            return executor.awaitTermination(таймаут_мс, TimeUnit.MILLISECONDS);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    public void закрыть() {
        close();
    }

    @Override
    public void close() {
        остановить();
        ожидать_завершения(5000);
        if (scheduler != null) {
            scheduler.shutdownNow();
        }
        if (!executor.isTerminated()) {
            executor.shutdownNow();
        }
    }
}
