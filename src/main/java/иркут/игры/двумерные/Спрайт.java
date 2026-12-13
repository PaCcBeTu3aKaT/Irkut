package иркут.игры.двумерные;

import иркут.графика.Холст;
import иркут.изображения.Изображение;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Двумерный спрайт с размером, точкой якоря, отражением и прозрачностью.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.двумерные")
public final class Спрайт {
    private ОбластьТекстуры region;
    private double width;
    private double height;
    private double anchorX = 0.5;
    private double anchorY = 0.5;
    private boolean flipX;
    private boolean flipY;
    private double opacity = 1.0;

    public Спрайт(Изображение изображение) {
        this(ОбластьТекстуры.из_изображения(изображение));
    }

    public Спрайт(ОбластьТекстуры область) {
        this.region = Objects.requireNonNull(область, "область");
        this.width = область.ширина();
        this.height = область.высота();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ОбластьТекстуры область() { return region; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void область(ОбластьТекстуры область) {
        this.region = Objects.requireNonNull(область, "область");
    }

    public double ширина() { return width; }
    public double высота() { return height; }

    public void размер(double ширина, double высота) {
        if (!Double.isFinite(ширина) || !Double.isFinite(высота) || ширина <= 0 || высота <= 0) {
            throw new IllegalArgumentException("Размеры спрайта должны быть положительными");
        }
        this.width = ширина;
        this.height = высота;
    }

    public double якорь_х() { return anchorX; }
    public double якорь_у() { return anchorY; }

    public void якорь(double x, double y) {
        if (!Double.isFinite(x) || !Double.isFinite(y)) {
            throw new IllegalArgumentException("Неконечный якорь спрайта");
        }
        this.anchorX = x;
        this.anchorY = y;
    }

    public boolean отражение_х() { return flipX; }
    public boolean отражение_у() { return flipY; }

    public void отражение(boolean горизонтально, boolean вертикально) {
        this.flipX = горизонтально;
        this.flipY = вертикально;
    }

    public double непрозрачность() { return opacity; }

    public void непрозрачность(double значение) {
        if (!Double.isFinite(значение) || значение < 0.0 || значение > 1.0) {
            throw new IllegalArgumentException("Непрозрачность должна быть в [0, 1]: " + значение);
        }
        this.opacity = значение;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void рисовать(Холст холст) {
        Objects.requireNonNull(холст, "холст");
        if (opacity <= 0.0) {
            return;
        }
        холст.сохранить();
        try {
            if (opacity < 1.0) {
                холст.непрозрачность(opacity);
            }
            if (flipX || flipY) {
                холст.масштаб(flipX ? -1.0 : 1.0, flipY ? -1.0 : 1.0);
            }
            double drawX = -anchorX * width;
            double drawY = -anchorY * height;
            region.рисовать(холст, drawX, drawY, width, height);
        } finally {
            холст.восстановить();
        }
    }
}
