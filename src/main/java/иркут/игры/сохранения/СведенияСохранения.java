package иркут.игры.сохранения;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Краткие сведения о файле слота сохранения.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.сохранения")
public final class СведенияСохранения {
    private final String slot;
    private final String title;
    private final int version;
    private final long savedAtMillis;
    private final long sizeBytes;
    private final boolean valid;

    СведенияСохранения(String slot, String title, int version, long savedAtMillis, long sizeBytes, boolean valid) {
        this.slot = Objects.requireNonNull(slot, "слот");
        this.title = Objects.requireNonNull(title, "название");
        this.version = version;
        this.savedAtMillis = savedAtMillis;
        this.sizeBytes = sizeBytes;
        this.valid = valid;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String слот() { return slot; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String название() { return title; }

    public int версия() { return version; }
    public long время_сохранения() { return savedAtMillis; }
    public long размер_байт() { return sizeBytes; }
    public boolean целостность_верна() { return valid; }
}
