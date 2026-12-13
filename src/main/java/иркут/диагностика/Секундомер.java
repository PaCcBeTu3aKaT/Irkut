package иркут.диагностика;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Высокоточный секундомер на базе монотонного таймера {@link System#nanoTime()}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.диагностика")
public final class Секундомер {
    private boolean running;
    private long startNs;
    private long accumulatedNs;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Секундомер запущенный() {
        Секундомер sw = new Секундомер();
        sw.запустить();
        return sw;
    }

    public static long замерить_мс(Runnable действие) {
        Objects.requireNonNull(действие, "действие");
        Секундомер sw = запущенный();
        try {
            действие.run();
        } finally {
            sw.остановить();
        }
        return sw.миллисекунд();
    }

    public boolean работает() { return running; }

    public void запустить() {
        if (!running) {
            running = true;
            startNs = System.nanoTime();
        }
    }

    public void остановить() {
        if (running) {
            accumulatedNs += Math.max(0L, System.nanoTime() - startNs);
            running = false;
        }
    }

    public void сбросить() {
        accumulatedNs = 0L;
        if (running) {
            startNs = System.nanoTime();
        }
    }

    public long наносекунд() {
        if (!running) return accumulatedNs;
        return accumulatedNs + Math.max(0L, System.nanoTime() - startNs);
    }

    public long микросекунд() { return наносекунд() / 1_000L; }
    public long миллисекунд() { return наносекунд() / 1_000_000L; }
    public double секунд() { return наносекунд() / 1_000_000_000.0; }
}
