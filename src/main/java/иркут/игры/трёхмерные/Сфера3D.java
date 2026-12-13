package иркут.игры.трёхмерные;

import иркут.математика.Вектор3;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Ограничивающая сфера в трёхмерном пространстве.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.трёхмерные")
public final class Сфера3D {
    private final Вектор3 center;
    private final double radius;

    public Сфера3D(Вектор3 центр, double радиус) {
        this.center = Objects.requireNonNull(центр, "центр");
        if (!Double.isFinite(радиус) || радиус < 0.0) {
            throw new IllegalArgumentException("Радиус сферы не может быть отрицательным: " + радиус);
        }
        this.radius = радиус;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор3 центр() { return center; }

    public double радиус() { return radius; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean содержит(Вектор3 точка) {
        Objects.requireNonNull(точка, "точка");
        return точка.вычесть(center).длина() <= radius + 1e-6;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean пересекает(Сфера3D другая) {
        Objects.requireNonNull(другая, "другая");
        double sumR = radius + другая.radius;
        return center.вычесть(другая.center).длина() <= sumR + 1e-6;
    }
}
