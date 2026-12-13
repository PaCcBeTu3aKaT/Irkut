package иркут.анимация.скелетная;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/** Локальное смещение, поворот и масштаб кости относительно её базового положения. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.анимация.скелетная")
public final class ПозаКости {
    private static final ПозаКости ПОКОЙ = new ПозаКости(0.0, 0.0, 0.0, 1.0, 1.0);

    private final double смещениеX;
    private final double смещениеY;
    private final double уголГрадусы;
    private final double масштабX;
    private final double масштабY;

    private ПозаКости(double смещениеX, double смещениеY, double уголГрадусы, double масштабX, double масштабY) {
        this.смещениеX = finite(смещениеX, "смещение X");
        this.смещениеY = finite(смещениеY, "смещение Y");
        this.уголГрадусы = finite(уголГрадусы, "угол");
        this.масштабX = finite(масштабX, "масштаб X");
        this.масштабY = finite(масштабY, "масштаб Y");
    }

    private static double finite(double v, String name) {
        if (!Double.isFinite(v)) throw new IllegalArgumentException("Неконечное значение: " + name);
        return v == 0.0 ? 0.0 : v;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПозаКости покой() {
        return ПОКОЙ;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПозаКости поворот(double уголГрадусы) {
        return new ПозаКости(0.0, 0.0, уголГрадусы, 1.0, 1.0);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПозаКости смещение(double смещениеX, double смещениеY) {
        return new ПозаКости(смещениеX, смещениеY, 0.0, 1.0, 1.0);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПозаКости создать(double смещениеX, double смещениеY, double уголГрадусы, double масштабX, double масштабY) {
        return new ПозаКости(смещениеX, смещениеY, уголГрадусы, масштабX, масштабY);
    }

    public double горизонтальное_смещение() { return смещениеX; }
    public double вертикальное_смещение() { return смещениеY; }
    public double угол_градусы() { return уголГрадусы; }
    public double горизонтальный_масштаб() { return масштабX; }
    public double вертикальный_масштаб() { return масштабY; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ПозаКости сложить(ПозаКости добавка) {
        Objects.requireNonNull(добавка, "добавка");
        return new ПозаКости(
                смещениеX + добавка.смещениеX,
                смещениеY + добавка.смещениеY,
                уголГрадусы + добавка.уголГрадусы,
                масштабX * добавка.масштабX,
                масштабY * добавка.масштабY);
    }

    /** Интерполирует две позы, выбирая кратчайшую дугу поворота в пределах [-180, 180] градусов. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ПозаКости интерполировать(ПозаКости начало, ПозаКости конец, double доля) {
        Objects.requireNonNull(начало, "начало");
        Objects.requireNonNull(конец, "конец");
        if (!Double.isFinite(доля)) throw new IllegalArgumentException("Доля интерполяции должна быть конечной");
        double dx = начало.смещениеX + (конец.смещениеX - начало.смещениеX) * доля;
        double dy = начало.смещениеY + (конец.смещениеY - начало.смещениеY) * доля;
        double diff = кратчайшая_разница_углов(начало.уголГрадусы, конец.уголГрадусы);
        double ang = начало.уголГрадусы + diff * доля;
        double sx = начало.масштабX + (конец.масштабX - начало.масштабX) * доля;
        double sy = начало.масштабY + (конец.масштабY - начало.масштабY) * доля;
        return new ПозаКости(dx, dy, ang, sx, sy);
    }

    public static double кратчайшая_разница_углов(double отУгла, double кУглу) {
        double d = (кУглу - отУгла) % 360.0;
        if (d > 180.0) d -= 360.0;
        if (d <= -180.0) d += 360.0;
        return d;
    }
}
