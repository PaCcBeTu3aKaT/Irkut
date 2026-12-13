package иркут.игры.двумерные;

import иркут.графика.Холст;
import иркут.изображения.Изображение;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Отдельный слой параллакс-фона с коэффициентом прокрутки, автосдвигом и повторением.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.двумерные")
public final class ПараллаксСлой {
    private final ОбластьТекстуры region;
    private final double factorX;
    private final double factorY;
    private double autoSpeedX;
    private double autoSpeedY;
    private double offsetX;
    private double offsetY;
    private boolean repeatX = true;
    private boolean repeatY;
    private double opacity = 1.0;

    public ПараллаксСлой(Изображение изображение, double коэффициент_x, double коэффициент_y) {
        this(ОбластьТекстуры.из_изображения(изображение), коэффициент_x, коэффициент_y);
    }

    public ПараллаксСлой(ОбластьТекстуры область, double коэффициент_x, double коэффициент_y) {
        this.region = Objects.requireNonNull(область, "область");
        this.factorX = finite(коэффициент_x, "коэффициент_x");
        this.factorY = finite(коэффициент_y, "коэффициент_y");
    }

    private static double finite(double v, String name) {
        if (!Double.isFinite(v)) {
            throw new IllegalArgumentException("Неконечное значение '" + name + "': " + v);
        }
        return v;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ОбластьТекстуры область() { return region; }

    public double коэффициент_х() { return factorX; }
    public double коэффициент_у() { return factorY; }

    public void автопрокрутка(double скорость_x, double скорость_y) {
        this.autoSpeedX = finite(скорость_x, "скорость_x");
        this.autoSpeedY = finite(скорость_y, "скорость_y");
    }

    public void смещение(double x, double y) {
        this.offsetX = finite(x, "x");
        this.offsetY = finite(y, "y");
    }

    public double смещение_х() { return offsetX; }
    public double смещение_у() { return offsetY; }

    public void повтор(boolean горизонтально, boolean вертикально) {
        this.repeatX = горизонтально;
        this.repeatY = вертикально;
    }

    public void непрозрачность(double значение) {
        finite(значение, "непрозрачность");
        if (значение < 0.0 || значение > 1.0) {
            throw new IllegalArgumentException("Непрозрачность должна быть в [0, 1]: " + значение);
        }
        this.opacity = значение;
    }

    public void обновить(double дельта) {
        double dt = finite(дельта, "дельта");
        if (dt < 0.0) {
            throw new IllegalArgumentException("Отрицательная дельта");
        }
        offsetX += autoSpeedX * dt;
        offsetY += autoSpeedY * dt;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void рисовать(Холст холст, double камера_x, double камера_y, double ширина_экрана, double высота_экрана) {
        Objects.requireNonNull(холст, "холст");
        if (opacity <= 0.0) {
            return;
        }
        double tw = region.ширина();
        double th = region.высота();
        double baseX = -камера_x * factorX + offsetX;
        double baseY = -камера_y * factorY + offsetY;

        холст.сохранить();
        try {
            if (opacity < 1.0) {
                холст.непрозрачность(opacity);
            }
            double startX = repeatX ? mod(baseX, tw) - tw : baseX;
            double endX = repeatX ? ширина_экрана + tw : baseX + tw;
            double startY = repeatY ? mod(baseY, th) - th : baseY;
            double endY = repeatY ? высота_экрана + th : baseY + th;

            for (double y = startY; y < endY; y += th) {
                for (double x = startX; x < endX; x += tw) {
                    region.рисовать(холст, x, y, tw, th);
                    if (!repeatX) {
                        break;
                    }
                }
                if (!repeatY) {
                    break;
                }
            }
        } finally {
            холст.восстановить();
        }
    }

    private static double mod(double value, double period) {
        double r = value % period;
        return r < 0.0 ? r + period : r;
    }
}
