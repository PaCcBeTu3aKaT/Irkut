package иркут.тестирование;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Программный набор и исполнитель автоматических тестов с хуками до/после каждого теста.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.тестирование")
public final class НаборТестов {
    private record Случай(String name, Runnable body) {}

    private final String name;
    private final List<Случай> cases = new ArrayList<>();
    private Runnable beforeEach;
    private Runnable afterEach;

    public НаборТестов(String название) {
        this.name = Objects.requireNonNull(название, "название");
        if (название.isBlank()) {
            throw new IllegalArgumentException("Пустое имя набора тестов");
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public НаборТестов перед_каждым(Runnable действие) {
        this.beforeEach = Objects.requireNonNull(действие, "действие");
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public НаборТестов после_каждого(Runnable действие) {
        this.afterEach = Objects.requireNonNull(действие, "действие");
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public НаборТестов тест(String имя, Runnable тело) {
        Objects.requireNonNull(имя, "имя");
        if (имя.isBlank()) {
            throw new IllegalArgumentException("Пустое имя теста");
        }
        cases.add(new Случай(имя, Objects.requireNonNull(тело, "тело")));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ОтчётТестов выполнить() {
        long suiteStart = System.nanoTime();
        List<РезультатТеста> results = new ArrayList<>(cases.size());
        for (Случай c : cases) {
            long start = System.nanoTime();
            Throwable failure = null;
            try {
                if (beforeEach != null) beforeEach.run();
                c.body.run();
            } catch (Throwable err) {
                failure = err;
            } finally {
                if (afterEach != null) {
                    try {
                        afterEach.run();
                    } catch (Throwable afterErr) {
                        if (failure == null) failure = afterErr;
                        else failure.addSuppressed(afterErr);
                    }
                }
            }
            long ms = (System.nanoTime() - start) / 1_000_000L;
            results.add(new РезультатТеста(c.name, failure == null, ms, failure));
        }
        long totalMs = (System.nanoTime() - suiteStart) / 1_000_000L;
        return new ОтчётТестов(name, results, totalMs);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ОтчётТестов выполнить_и_проверить() {
        ОтчётТестов report = выполнить();
        if (!report.успешен()) {
            throw new AssertionError(report.текст());
        }
        return report;
    }
}
