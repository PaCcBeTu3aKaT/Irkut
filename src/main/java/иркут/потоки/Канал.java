package иркут.потоки;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayDeque;
import java.util.Objects;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Потокобезопасный канал передачи сообщений между потоками с поддержкой закрытия и обратного давления.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.потоки")
public final class Канал<T> implements AutoCloseable {
    private final int capacity;
    private final ArrayDeque<T> queue = new ArrayDeque<>();
    private final ReentrantLock lock = new ReentrantLock();
    private final Condition notEmpty = lock.newCondition();
    private final Condition notFull = lock.newCondition();
    private boolean closed;

    private Канал(int capacity) {
        this.capacity = capacity;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static <T> Канал<T> неограниченный() {
        return new Канал<>(0);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static <T> Канал<T> ограниченный(int ёмкость) {
        if (ёмкость < 1) {
            throw new IllegalArgumentException("Ёмкость ограниченного канала должна быть >= 1: " + ёмкость);
        }
        return new Канал<>(ёмкость);
    }

    public int ёмкость() { return capacity; }

    public boolean закрыт() {
        lock.lock();
        try {
            return closed;
        } finally {
            lock.unlock();
        }
    }

    public int размер() {
        lock.lock();
        try {
            return queue.size();
        } finally {
            lock.unlock();
        }
    }

    public boolean пустой() {
        return размер() == 0;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean отправить(T значение) {
        Objects.requireNonNull(значение, "значение");
        lock.lock();
        try {
            while (capacity > 0 && queue.size() >= capacity && !closed) {
                notFull.await();
            }
            if (closed) {
                return false;
            }
            queue.addLast(значение);
            notEmpty.signal();
            return true;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        } finally {
            lock.unlock();
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean попытаться_отправить(T значение) {
        Objects.requireNonNull(значение, "значение");
        lock.lock();
        try {
            if (closed || (capacity > 0 && queue.size() >= capacity)) {
                return false;
            }
            queue.addLast(значение);
            notEmpty.signal();
            return true;
        } finally {
            lock.unlock();
        }
    }

    public T принять() {
        lock.lock();
        try {
            while (queue.isEmpty() && !closed) {
                notEmpty.await();
            }
            if (queue.isEmpty()) {
                return null;
            }
            T val = queue.removeFirst();
            notFull.signal();
            return val;
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return null;
        } finally {
            lock.unlock();
        }
    }

    public T попытаться_принять() {
        lock.lock();
        try {
            if (queue.isEmpty()) {
                return null;
            }
            T val = queue.removeFirst();
            notFull.signal();
            return val;
        } finally {
            lock.unlock();
        }
    }

    public void закрыть() {
        close();
    }

    @Override
    public void close() {
        lock.lock();
        try {
            closed = true;
            notEmpty.signalAll();
            notFull.signalAll();
        } finally {
            lock.unlock();
        }
    }
}
