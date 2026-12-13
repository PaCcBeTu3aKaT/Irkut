package иркут.игры;

import иркут.графика.Холст;
import иркут.математика.Вектор2;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Двумерное преобразование (позиция, поворот в градусах и масштаб) с поддержкой иерархии.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public final class Преобразование {
    private final Сущность owner;
    private double x;
    private double y;
    private double rotation;
    private double scaleX = 1.0;
    private double scaleY = 1.0;

    public Преобразование() {
        this.owner = null;
    }

    Преобразование(Сущность owner) {
        this.owner = owner;
    }

    private record МировыеДанные(double x, double y, double rotation, double scaleX, double scaleY) {}

    private МировыеДанные вычислить_мировые() {
        Сущность parent = owner == null ? null : owner.родитель();
        if (parent == null) {
            return new МировыеДанные(x, y, rotation, scaleX, scaleY);
        }
        МировыеДанные p = parent.преобразование().вычислить_мировые();
        double rad = Math.toRadians(p.rotation);
        double cos = Math.cos(rad);
        double sin = Math.sin(rad);
        double sx = x * p.scaleX;
        double sy = y * p.scaleY;
        double wx = p.x + sx * cos - sy * sin;
        double wy = p.y + sx * sin + sy * cos;
        return new МировыеДанные(wx, wy, p.rotation + rotation, p.scaleX * scaleX, p.scaleY * scaleY);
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
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void положение(Вектор2 позиция) {
        Objects.requireNonNull(позиция, "позиция");
        положение(позиция.getX(), позиция.getY());
    }

    public void сдвинуть(double dx, double dy) {
        this.x += Прямоугольник.конечное(dx, "dx");
        this.y += Прямоугольник.конечное(dy, "dy");
    }

    public double поворот() { return rotation; }

    public void поворот(double градусы) {
        this.rotation = Прямоугольник.конечное(градусы, "градусы");
    }

    public void повернуть(double дельта_градусов) {
        this.rotation += Прямоугольник.конечное(дельта_градусов, "дельта_градусов");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор2 масштаб() {
        return new Вектор2((float) scaleX, (float) scaleY);
    }

    public double масштаб_х() { return scaleX; }
    public double масштаб_у() { return scaleY; }

    public void масштаб(double sx, double sy) {
        Прямоугольник.конечное(sx, "масштаб_х");
        Прямоугольник.конечное(sy, "масштаб_у");
        if (sx == 0.0 || sy == 0.0) {
            throw new IllegalArgumentException("Нулевой масштаб недопустим");
        }
        this.scaleX = sx;
        this.scaleY = sy;
    }

    public void масштаб(double единый) {
        масштаб(единый, единый);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор2 мировая_позиция() {
        МировыеДанные d = вычислить_мировые();
        return new Вектор2((float) d.x, (float) d.y);
    }

    public double мировой_поворот() {
        return вычислить_мировые().rotation;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор2 мировой_масштаб() {
        МировыеДанные d = вычислить_мировые();
        return new Вектор2((float) d.scaleX, (float) d.scaleY);
    }

    public void сбросить() {
        x = 0.0;
        y = 0.0;
        rotation = 0.0;
        scaleX = 1.0;
        scaleY = 1.0;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void применить(Холст холст) {
        Objects.requireNonNull(холст, "холст");
        applyValues(холст, x, y, rotation, scaleX, scaleY);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void применить_мировое(Холст холст) {
        Objects.requireNonNull(холст, "холст");
        МировыеДанные d = вычислить_мировые();
        applyValues(холст, d.x, d.y, d.rotation, d.scaleX, d.scaleY);
    }

    private static void applyValues(Холст холст, double tx, double ty, double deg, double sx, double sy) {
        if (tx != 0.0 || ty != 0.0) {
            холст.перенос(tx, ty);
        }
        if (deg != 0.0) {
            холст.поворот(deg);
        }
        if (sx != 1.0 || sy != 1.0) {
            холст.масштаб(sx, sy);
        }
    }
}
