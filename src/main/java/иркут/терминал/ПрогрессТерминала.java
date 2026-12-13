package иркут.терминал;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Текстовый индикатор прогресса для консольных утилит и фоновых задач.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.терминал")
public final class ПрогрессТерминала {
    private final long total;
    private final int width;
    private long current;
    private String label = "";

    public ПрогрессТерминала(long всего, int ширина) {
        if (всего < 1 || ширина < 4) {
            throw new IllegalArgumentException("Всего >= 1 и ширина >= 4");
        }
        this.total = всего;
        this.width = ширина;
    }

    public ПрогрессТерминала(long всего) {
        this(всего, 20);
    }

    public long всего() { return total; }
    public synchronized long текущее() { return current; }
    public int ширина() { return width; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public synchronized ПрогрессТерминала подпись(String текст) {
        this.label = Objects.requireNonNull(текст, "текст");
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public synchronized ПрогрессТерминала значение(long значение) {
        this.current = Math.max(0L, Math.min(total, значение));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public synchronized ПрогрессТерминала шаг(long дельта) {
        return значение(this.current + дельта);
    }

    public synchronized int процент() {
        return (int) Math.min(100L, Math.round((current * 100.0) / total));
    }

    public synchronized boolean завершён() {
        return current >= total;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public synchronized String строка() {
        int filled = (int) Math.round((current * (double) width) / total);
        filled = Math.max(0, Math.min(width, filled));
        StringBuilder sb = new StringBuilder();
        sb.append('[');
        sb.append("#".repeat(filled));
        sb.append("-".repeat(width - filled));
        sb.append("] ").append(процент()).append("% (").append(current).append('/').append(total).append(')');
        if (!label.isEmpty()) {
            sb.append(' ').append(label);
        }
        return sb.toString();
    }
}
