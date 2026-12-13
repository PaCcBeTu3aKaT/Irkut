package иркут.архивы;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Метаданные одной записи внутри ZIP-архива.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.архивы")
public final class ЗаписьАрхива {
    private final String path;
    private final long size;
    private final long compressedSize;
    private final boolean directory;
    private final long modifiedMillis;

    ЗаписьАрхива(String path, long size, long compressedSize, boolean directory, long modifiedMillis) {
        this.path = Objects.requireNonNull(path);
        this.size = size;
        this.compressedSize = compressedSize;
        this.directory = directory;
        this.modifiedMillis = modifiedMillis;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String путь() { return path; }

    public long размер() { return size; }
    public long сжатый_размер() { return compressedSize; }
    public boolean каталог() { return directory; }
    public long время_изменения() { return modifiedMillis; }
}
