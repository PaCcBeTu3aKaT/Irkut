package иркут.игры.навигация;

import иркут.рантайм.IrkutMetadata;

/**
 * Неизменяемые целочисленные координаты ячейки навигационной сетки.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.навигация")
public final class ТочкаСетки {
    private final int x;
    private final int y;

    public ТочкаСетки(int x, int y) {
        this.x = x;
        this.y = y;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ТочкаСетки создать(int x, int y) {
        return new ТочкаСетки(x, y);
    }

    public int координата_х() { return x; }
    public int координата_у() { return y; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТочкаСетки сдвинуть(int dx, int dy) {
        return new ТочкаСетки(x + dx, y + dy);
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof ТочкаСетки other && x == other.x && y == other.y;
    }

    @Override
    public int hashCode() {
        return 31 * x + y;
    }

    @Override
    public String toString() {
        return "(" + x + ", " + y + ")";
    }
}
