package иркут.планировщик;

import иркут.рантайм.IrkutMetadata;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Фоновый планировщик именованных отложенных, периодических и cron-задач.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.планировщик")
public final class ПланировщикФона implements AutoCloseable {
    private static final class ЗаписьЗадачи {
        volatile ScheduledFuture<?> future;
        final AtomicBoolean cancelled = new AtomicBoolean(false);
        final AtomicLong runs = new AtomicLong(0);
    }

    private final ScheduledExecutorService scheduler;
    private final Map<String, ЗаписьЗадачи> tasks = new ConcurrentHashMap<>();
    private volatile boolean closed;

    public ПланировщикФона() {
        this(2);
    }

    public ПланировщикФона(int потоков) {
        if (потоков < 1) {
            throw new IllegalArgumentException("Число потоков >= 1: " + потоков);
        }
        AtomicLong idx = new AtomicLong(1);
        this.scheduler = Executors.newScheduledThreadPool(потоков, r -> {
            Thread t = new Thread(r, "Иркут-планировщик-" + idx.getAndIncrement());
            t.setDaemon(true);
            return t;
        });
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ПланировщикФона через(String имя, long задержка_мс, Runnable задача) {
        validateNameAndTask(имя, задача);
        if (задержка_мс < 0) throw new IllegalArgumentException("Задержка >= 0");
        ЗаписьЗадачи rec = register(имя);
        rec.future = scheduler.schedule(() -> {
            if (rec.cancelled.get() || closed) return;
            try {
                задача.run();
                rec.runs.incrementAndGet();
            } finally {
                tasks.remove(имя, rec);
            }
        }, задержка_мс, TimeUnit.MILLISECONDS);
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ПланировщикФона каждые(String имя, long начальная_задержка_мс, long период_мс, Runnable задача) {
        validateNameAndTask(имя, задача);
        if (начальная_задержка_мс < 0 || период_мс < 1) {
            throw new IllegalArgumentException("Задержка >= 0 и период >= 1 мс");
        }
        ЗаписьЗадачи rec = register(имя);
        rec.future = scheduler.scheduleAtFixedRate(() -> {
            if (rec.cancelled.get() || closed) return;
            try {
                задача.run();
                rec.runs.incrementAndGet();
            } catch (Throwable ignored) {
            }
        }, начальная_задержка_мс, период_мс, TimeUnit.MILLISECONDS);
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ПланировщикФона по_крону(String имя, РасписаниеКрон расписание, Runnable задача) {
        validateNameAndTask(имя, задача);
        Objects.requireNonNull(расписание, "расписание");
        ЗаписьЗадачи rec = register(имя);
        scheduleNextCron(имя, расписание, задача, rec);
        return this;
    }

    private void scheduleNextCron(String name, РасписаниеКрон cron, Runnable task, ЗаписьЗадачи rec) {
        if (closed || rec.cancelled.get()) return;
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime next = cron.следующий_запуск(now);
        long delayMs = Math.max(1L, Duration.between(now, next).toMillis());
        rec.future = scheduler.schedule(() -> {
            if (rec.cancelled.get() || closed) return;
            try {
                task.run();
                rec.runs.incrementAndGet();
            } catch (Throwable ignored) {
            } finally {
                if (!rec.cancelled.get() && !closed) {
                    scheduleNextCron(name, cron, task, rec);
                }
            }
        }, delayMs, TimeUnit.MILLISECONDS);
    }

    private void validateNameAndTask(String name, Runnable task) {
        if (closed) throw new IllegalStateException("Планировщик закрыт");
        Objects.requireNonNull(name, "имя");
        if (name.isBlank()) throw new IllegalArgumentException("Пустое имя задачи");
        Objects.requireNonNull(task, "задача");
    }

    private synchronized ЗаписьЗадачи register(String name) {
        отменить(name);
        ЗаписьЗадачи rec = new ЗаписьЗадачи();
        tasks.put(name, rec);
        return rec;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean отменить(String имя) {
        Objects.requireNonNull(имя, "имя");
        ЗаписьЗадачи rec = tasks.remove(имя);
        if (rec == null) return false;
        rec.cancelled.set(true);
        if (rec.future != null) {
            rec.future.cancel(false);
        }
        return true;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean активен(String имя) {
        Objects.requireNonNull(имя, "имя");
        ЗаписьЗадачи rec = tasks.get(имя);
        return rec != null && !rec.cancelled.get() && (rec.future == null || !rec.future.isDone());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<String> активные_задачи() {
        return List.copyOf(tasks.keySet());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public long запусков(String имя) {
        Objects.requireNonNull(имя, "имя");
        ЗаписьЗадачи rec = tasks.get(имя);
        return rec == null ? 0L : rec.runs.get();
    }

    public int количество() {
        return tasks.size();
    }

    public void закрыть() {
        close();
    }

    @Override
    public void close() {
        if (!closed) {
            closed = true;
            for (ЗаписьЗадачи rec : tasks.values()) {
                rec.cancelled.set(true);
                if (rec.future != null) rec.future.cancel(false);
            }
            tasks.clear();
            scheduler.shutdownNow();
        }
    }
}
