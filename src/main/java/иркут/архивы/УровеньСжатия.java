package иркут.архивы;

import иркут.рантайм.IrkutMetadata;
import java.util.zip.Deflater;

/**
 * Уровень сжатия для архивов ZIP и потоков GZIP.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.архивы")
public enum УровеньСжатия {
    БЕЗ_СЖАТИЯ(Deflater.NO_COMPRESSION),
    БЫСТРОЕ(Deflater.BEST_SPEED),
    СТАНДАРТНОЕ(Deflater.DEFAULT_COMPRESSION),
    МАКСИМАЛЬНОЕ(Deflater.BEST_COMPRESSION);

    private final int zipLevel;

    УровеньСжатия(int zipLevel) {
        this.zipLevel = zipLevel;
    }

    int level() {
        return zipLevel;
    }
}
