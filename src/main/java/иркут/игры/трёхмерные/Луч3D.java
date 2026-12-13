package иркут.игры.трёхмерные;

import иркут.математика.Вектор3;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Трёхмерный луч с началом и нормализованным направлением, поддерживающий проверку пересечений.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.трёхмерные")
public final class Луч3D {
    private final Вектор3 origin;
    private final Вектор3 direction;

    public Луч3D(Вектор3 начало, Вектор3 направление) {
        this.origin = Objects.requireNonNull(начало, "начало");
        Objects.requireNonNull(направление, "направление");
        Вектор3 norm = направление.нормализовать();
        if (norm.длина() == 0.0f) {
            throw new IllegalArgumentException("Нулевое направление луча");
        }
        this.direction = norm;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор3 начало() { return origin; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор3 направление() { return direction; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор3 точка(double расстояние) {
        return origin.сложить(direction.умножить((float) расстояние));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public double расстояние_до_ящика(ОграничивающийЯщик ящик) {
        Objects.requireNonNull(ящик, "ящик");
        double tMin = 0.0;
        double tMax = Double.POSITIVE_INFINITY;
        double[] orig = { origin.getX(), origin.getY(), origin.getZ() };
        double[] dir = { direction.getX(), direction.getY(), direction.getZ() };
        double[] bMin = { ящик.минимум().getX(), ящик.минимум().getY(), ящик.минимум().getZ() };
        double[] bMax = { ящик.максимум().getX(), ящик.максимум().getY(), ящик.максимум().getZ() };

        for (int i = 0; i < 3; i++) {
            if (Math.abs(dir[i]) < 1e-8) {
                if (orig[i] < bMin[i] || orig[i] > bMax[i]) return -1.0;
            } else {
                double inv = 1.0 / dir[i];
                double t1 = (bMin[i] - orig[i]) * inv;
                double t2 = (bMax[i] - orig[i]) * inv;
                if (t1 > t2) { double tmp = t1; t1 = t2; t2 = tmp; }
                tMin = Math.max(tMin, t1);
                tMax = Math.min(tMax, t2);
                if (tMin > tMax) return -1.0;
            }
        }
        return tMin;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public double расстояние_до_сферы(Сфера3D сфера) {
        Objects.requireNonNull(сфера, "сфера");
        Вектор3 oc = origin.вычесть(сфера.центр());
        double b = oc.скалярное(direction);
        double c = oc.скалярное(oc) - сфера.радиус() * сфера.радиус();
        double disc = b * b - c;
        if (disc < 0.0) return -1.0;
        double sq = Math.sqrt(disc);
        double t1 = -b - sq;
        if (t1 >= 0.0) return t1;
        double t2 = -b + sq;
        return t2 >= 0.0 ? t2 : -1.0;
    }
}
