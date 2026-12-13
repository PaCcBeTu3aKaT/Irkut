package иркут.потоки;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;

/**
 * Разделяемая блокировка чтения-записи с гарантированным освобождением в блоке.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.потоки")
public final class БлокировкаЧтенияЗаписи {
    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void читать(Runnable действие) {
        Objects.requireNonNull(действие, "действие");
        var readLock = lock.readLock();
        readLock.lock();
        try {
            действие.run();
        } finally {
            readLock.unlock();
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public <T> T читать(Supplier<T> действие) {
        Objects.requireNonNull(действие, "действие");
        var readLock = lock.readLock();
        readLock.lock();
        try {
            return действие.get();
        } finally {
            readLock.unlock();
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void писать(Runnable действие) {
        Objects.requireNonNull(действие, "действие");
        var writeLock = lock.writeLock();
        writeLock.lock();
        try {
            действие.run();
        } finally {
            writeLock.unlock();
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public <T> T писать(Supplier<T> действие) {
        Objects.requireNonNull(действие, "действие");
        var writeLock = lock.writeLock();
        writeLock.lock();
        try {
            return действие.get();
        } finally {
            writeLock.unlock();
        }
    }
}
