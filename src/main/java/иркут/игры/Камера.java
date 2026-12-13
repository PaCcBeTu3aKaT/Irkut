package иркут.игры;

import иркут.графика.Холст;
import иркут.математика.Вектор2;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
import java.util.Random;

/**
 * Двумерная игровая камера с приближением, поворотом, слежением, ограничениями и тряской.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public final class Камера {
    private double x;
    private double y;
    private double width;
    private double height;
    private double zoom = 1.0;
    private double rotation;
    private Прямоугольник bounds;

    private final Random random = new Random(0x49524B5554L);
    private double shakeAmplitude;
    private double shakeDuration;
    private double shakeRemaining;
    private double shakeOffsetX;
    private double shakeOffsetY;

    public Камера(double ширина, double высота) {
        this.width = Прямоугольник.положительное(ширина, "ширина");
        this.height = Прямоугольник.положительное(высота, "высота");
        this.x = this.width * 0.5;
        this.y = this.height * 0.5;
    }

    public double ширина() { return width; }
    public double высота() { return height; }

    public void размер(double ширина, double высота) {
        this.width = Прямоугольник.положительное(ширина, "ширина");
        this.height = Прямоугольник.положительное(высота, "высота");
        clampToBounds();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор2 позиция() {
        return new Вектор2((float) x, (float) y);
    }

    public double координата_х() { return x; }
    public double координата_у() { return y; }

    public void положение(double x, double y) {
        this.x = Прямоугольник.конечное(x, "x");
        this.y = Прямоугольник.конечное(y, "y");
        clampToBounds();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void положение(Вектор2 точка) {
        Objects.requireNonNull(точка, "точка");
        положение(точка.getX(), точка.getY());
    }

    public void сдвинуть(double dx, double dy) {
        положение(x + Прямоугольник.конечное(dx, "dx"), y + Прямоугольник.конечное(dy, "dy"));
    }

    public double приближение() { return zoom; }

    public void приближение(double масштаб) {
        this.zoom = Прямоугольник.положительное(масштаб, "масштаб");
        clampToBounds();
    }

    public double поворот() { return rotation; }

    public void поворот(double градусы) {
        this.rotation = Прямоугольник.конечное(градусы, "градусы");
    }

    public Прямоугольник ограничения() { return bounds; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void ограничения(Прямоугольник границы) {
        this.bounds = Objects.requireNonNull(границы, "границы");
        clampToBounds();
    }

    public void сбросить_ограничения() {
        this.bounds = null;
    }

    public void следовать(double цель_x, double цель_y, double плавность, double дельта) {
        Прямоугольник.конечное(цель_x, "цель_x");
        Прямоугольник.конечное(цель_y, "цель_y");
        Прямоугольник.неотрицательное(плавность, "плавность");
        Прямоугольник.неотрицательное(дельта, "дельта");
        if (плавность == 0.0 || дельта == 0.0) {
            return;
        }
        double alpha = 1.0 - Math.exp(-плавность * дельта);
        положение(x + (цель_x - x) * alpha, y + (цель_y - y) * alpha);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void следовать(Вектор2 цель, double плавность, double дельта) {
        Objects.requireNonNull(цель, "цель");
        следовать(цель.getX(), цель.getY(), плавность, дельта);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void следовать(Сущность цель, double плавность, double дельта) {
        Objects.requireNonNull(цель, "цель");
        Вектор2 pos = цель.преобразование().мировая_позиция();
        следовать(pos.getX(), pos.getY(), плавность, дельта);
    }

    public void тряска(double амплитуда, double длительность) {
        double amp = Прямоугольник.неотрицательное(амплитуда, "амплитуда");
        double dur = Прямоугольник.неотрицательное(длительность, "длительность");
        if (amp == 0.0 || dur == 0.0) {
            shakeAmplitude = 0.0;
            shakeDuration = 0.0;
            shakeRemaining = 0.0;
            shakeOffsetX = 0.0;
            shakeOffsetY = 0.0;
            return;
        }
        shakeAmplitude = Math.max(shakeAmplitude, amp);
        shakeDuration = Math.max(shakeDuration, dur);
        shakeRemaining = Math.max(shakeRemaining, dur);
    }

    public void обновить(double дельта) {
        double dt = Прямоугольник.неотрицательное(дельта, "дельта");
        if (shakeRemaining <= 0.0) {
            shakeOffsetX = 0.0;
            shakeOffsetY = 0.0;
            shakeAmplitude = 0.0;
            shakeDuration = 0.0;
            return;
        }
        shakeRemaining = Math.max(0.0, shakeRemaining - dt);
        if (shakeRemaining == 0.0) {
            shakeOffsetX = 0.0;
            shakeOffsetY = 0.0;
            shakeAmplitude = 0.0;
            shakeDuration = 0.0;
        } else {
            double decay = shakeRemaining / shakeDuration;
            double currentAmp = shakeAmplitude * decay;
            shakeOffsetX = (random.nextDouble() * 2.0 - 1.0) * currentAmp;
            shakeOffsetY = (random.nextDouble() * 2.0 - 1.0) * currentAmp;
        }
    }

    private void clampToBounds() {
        if (bounds == null) {
            return;
        }
        double halfW = (width / zoom) * 0.5;
        double halfH = (height / zoom) * 0.5;
        if (bounds.ширина() <= halfW * 2.0) {
            x = bounds.лево() + bounds.ширина() * 0.5;
        } else {
            x = Math.max(bounds.лево() + halfW, Math.min(bounds.право() - halfW, x));
        }
        if (bounds.высота() <= halfH * 2.0) {
            y = bounds.верх() + bounds.высота() * 0.5;
        } else {
            y = Math.max(bounds.верх() + halfH, Math.min(bounds.низ() - halfH, y));
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор2 экран_в_мир(double экран_x, double экран_y) {
        Прямоугольник.конечное(экран_x, "экран_x");
        Прямоугольник.конечное(экран_y, "экран_y");
        double rx = (экран_x - width * 0.5) / zoom;
        double ry = (экран_y - height * 0.5) / zoom;
        double rad = Math.toRadians(rotation);
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        double wx = (x + shakeOffsetX) + (rx * cos - ry * sin);
        double wy = (y + shakeOffsetY) + (rx * sin + ry * cos);
        return new Вектор2((float) wx, (float) wy);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Вектор2 экран_в_мир(double экран_x, double экран_y, ОбластьПросмотра область) {
        Objects.requireNonNull(область, "область");
        Вектор2 local = область.экран_в_область(экран_x, экран_y);
        return экран_в_мир(local.getX(), local.getY());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор2 мир_в_экран(double мир_x, double мир_y) {
        Прямоугольник.конечное(мир_x, "мир_x");
        Прямоугольник.конечное(мир_y, "мир_y");
        double dx = мир_x - (x + shakeOffsetX);
        double dy = мир_y - (y + shakeOffsetY);
        double rad = Math.toRadians(rotation);
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        double rx = dx * cos + dy * sin;
        double ry = -dx * sin + dy * cos;
        return new Вектор2((float) (width * 0.5 + rx * zoom), (float) (height * 0.5 + ry * zoom));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Вектор2 мир_в_экран(double мир_x, double мир_y, ОбластьПросмотра область) {
        Objects.requireNonNull(область, "область");
        Вектор2 vp = мир_в_экран(мир_x, мир_y);
        return область.область_в_экран(vp.getX(), vp.getY());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Прямоугольник видимая_область() {
        Вектор2 c0 = экран_в_мир(0, 0);
        Вектор2 c1 = экран_в_мир(width, 0);
        Вектор2 c2 = экран_в_мир(width, height);
        Вектор2 c3 = экран_в_мир(0, height);
        double minX = Math.min(Math.min(c0.getX(), c1.getX()), Math.min(c2.getX(), c3.getX()));
        double maxX = Math.max(Math.max(c0.getX(), c1.getX()), Math.max(c2.getX(), c3.getX()));
        double minY = Math.min(Math.min(c0.getY(), c1.getY()), Math.min(c2.getY(), c3.getY()));
        double maxY = Math.max(Math.max(c0.getY(), c1.getY()), Math.max(c2.getY(), c3.getY()));
        return new Прямоугольник(minX, minY, Math.max(0.0, maxX - minX), Math.max(0.0, maxY - minY));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean видит(Прямоугольник прямоугольник) {
        Objects.requireNonNull(прямоугольник, "прямоугольник");
        return видимая_область().пересекает(прямоугольник);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void применить(Холст холст) {
        Objects.requireNonNull(холст, "холст");
        холст.перенос(width * 0.5, height * 0.5);
        if (zoom != 1.0) {
            холст.масштаб(zoom, zoom);
        }
        if (rotation != 0.0) {
            холст.поворот(-rotation);
        }
        холст.перенос(-(x + shakeOffsetX), -(y + shakeOffsetY));
    }
}
