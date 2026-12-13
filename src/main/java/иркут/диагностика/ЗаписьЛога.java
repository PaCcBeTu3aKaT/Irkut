package иркут.диагностика;

import иркут.рантайм.IrkutMetadata;
import java.time.Instant;
import java.util.Objects;

/**
 * Неизменяемая запись структурированного журнала событий.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.диагностика")
public final class ЗаписьЛога {
    private final long timestampMillis;
    private final УровеньЛога level;
    private final String loggerName;
    private final String threadName;
    private final String message;
    private final Throwable error;

    ЗаписьЛога(long timestampMillis, УровеньЛога level, String loggerName, String threadName, String message, Throwable error) {
        this.timestampMillis = timestampMillis;
        this.level = Objects.requireNonNull(level);
        this.loggerName = Objects.requireNonNull(loggerName);
        this.threadName = Objects.requireNonNull(threadName);
        this.message = Objects.requireNonNull(message);
        this.error = error;
    }

    public long время_мс() { return timestampMillis; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public УровеньЛога уровень() { return level; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String источник() { return loggerName; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String поток() { return threadName; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String сообщение() { return message; }

    public Throwable исключение() { return error; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String форматировать() {
        String base = Instant.ofEpochMilli(timestampMillis) + " [" + level.name() + "] [" + threadName + "] " + loggerName + ": " + message;
        return error == null ? base : base + " | " + error;
    }

    @Override
    public String toString() {
        return форматировать();
    }
}
