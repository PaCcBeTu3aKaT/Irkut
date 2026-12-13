package иркут.система;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Результат завершения внешнего процесса (код возврата, stdout, stderr, длительность).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.система")
public final class РезультатПроцесса {
    private final int exitCode;
    private final String stdout;
    private final String stderr;
    private final long durationMillis;
    private final boolean timedOut;

    РезультатПроцесса(int exitCode, String stdout, String stderr, long durationMillis, boolean timedOut) {
        this.exitCode = exitCode;
        this.stdout = Objects.requireNonNull(stdout);
        this.stderr = Objects.requireNonNull(stderr);
        this.durationMillis = durationMillis;
        this.timedOut = timedOut;
    }

    public int код() { return exitCode; }
    public boolean успешен() { return !timedOut && exitCode == 0; }
    public boolean истёк_таймаут() { return timedOut; }
    public long длительность_мс() { return durationMillis; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String вывод() { return stdout; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String ошибки() { return stderr; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String объединённый_вывод() {
        if (stderr.isEmpty()) return stdout;
        if (stdout.isEmpty()) return stderr;
        return stdout + "\n" + stderr;
    }
}
