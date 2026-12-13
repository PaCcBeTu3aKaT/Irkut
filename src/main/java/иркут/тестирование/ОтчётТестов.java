package иркут.тестирование;

import иркут.рантайм.IrkutMetadata;
import java.util.List;
import java.util.Objects;

/**
 * Сводный отчёт выполнения {@link НаборТестов}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.тестирование")
public final class ОтчётТестов {
    private final String suiteName;
    private final List<РезультатТеста> results;
    private final long totalDurationMillis;

    ОтчётТестов(String suiteName, List<РезультатТеста> results, long totalDurationMillis) {
        this.suiteName = Objects.requireNonNull(suiteName);
        this.results = List.copyOf(results);
        this.totalDurationMillis = totalDurationMillis;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String название() { return suiteName; }

    public int всего() { return results.size(); }

    public int пройдено() {
        int c = 0;
        for (РезультатТеста r : results) {
            if (r.успешен()) c++;
        }
        return c;
    }

    public int провалено() { return всего() - пройдено(); }
    public boolean успешен() { return провалено() == 0; }
    public long длительность_мс() { return totalDurationMillis; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<РезультатТеста> результаты() { return results; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String текст() {
        StringBuilder sb = new StringBuilder();
        sb.append(suiteName).append(": ").append(пройдено()).append('/').append(всего())
                .append(" пройдено (").append(totalDurationMillis).append(" мс)");
        for (РезультатТеста r : results) {
            sb.append('\n').append(r.успешен() ? "[OK] " : "[FAIL] ")
                    .append(r.имя()).append(" (").append(r.длительность_мс()).append(" мс)");
            if (!r.успешен() && r.ошибка() != null) {
                sb.append(" -> ").append(r.ошибка().getMessage());
            }
        }
        return sb.toString();
    }

    @Override
    public String toString() {
        return текст();
    }
}
