package иркут.тестирование;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Результат выполнения одного тестового сценария.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.тестирование")
public final class РезультатТеста {
    private final String name;
    private final boolean passed;
    private final long durationMillis;
    private final Throwable error;

    РезультатТеста(String name, boolean passed, long durationMillis, Throwable error) {
        this.name = Objects.requireNonNull(name);
        this.passed = passed;
        this.durationMillis = durationMillis;
        this.error = error;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String имя() { return name; }

    public boolean успешен() { return passed; }
    public long длительность_мс() { return durationMillis; }
    public Throwable ошибка() { return error; }
}
