package иркут.игры.двумерные;

import иркут.графика.Холст;
import иркут.изображения.Изображение;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Прямоугольная область исходного {@link Изображение}, используемая как кадр или текстура спрайта.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.двумерные")
public final class ОбластьТекстуры {
    private final Изображение source;
    private final int x;
    private final int y;
    private final int width;
    private final int height;
    private Изображение cachedCrop;

    public ОбластьТекстуры(Изображение источник, int x, int y, int ширина, int высота) {
        this.source = Objects.requireNonNull(источник, "источник");
        if (ширина <= 0 || высота <= 0) {
            throw new IllegalArgumentException("Размеры области должны быть положительными: " + ширина + "x" + высота);
        }
        if (x < 0 || y < 0 || (long) x + ширина > источник.ширина() || (long) y + высота > источник.высота()) {
            throw new IndexOutOfBoundsException("Область выходит за границы изображения");
        }
        this.x = x;
        this.y = y;
        this.width = ширина;
        this.height = высота;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ОбластьТекстуры из_изображения(Изображение источник) {
        Objects.requireNonNull(источник, "источник");
        return new ОбластьТекстуры(источник, 0, 0, источник.ширина(), источник.высота());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Изображение источник() { return source; }

    public int координата_х() { return x; }
    public int координата_у() { return y; }
    public int ширина() { return width; }
    public int высота() { return height; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ОбластьТекстуры вырезать(int dx, int dy, int ширина, int высота) {
        if (dx < 0 || dy < 0 || (long) dx + ширина > this.width || (long) dy + высота > this.height) {
            throw new IndexOutOfBoundsException("Подобласть выходит за границы области текстуры");
        }
        return new ОбластьТекстуры(source, x + dx, y + dy, ширина, высота);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Изображение изображение() {
        if (cachedCrop == null) {
            if (x == 0 && y == 0 && width == source.ширина() && height == source.высота()) {
                cachedCrop = source;
            } else {
                cachedCrop = source.обрезать(x, y, width, height);
            }
        }
        return cachedCrop;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void рисовать(Холст холст, double позиция_x, double позиция_y, double ширина, double высота) {
        Objects.requireNonNull(холст, "холст");
        холст.рисовать_изображение(изображение(), позиция_x, позиция_y, ширина, высота);
    }
}
