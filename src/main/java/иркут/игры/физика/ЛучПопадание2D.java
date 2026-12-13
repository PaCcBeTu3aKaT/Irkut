package иркут.игры.физика;

import иркут.математика.Вектор2;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Результат попадания двумерного луча в твёрдое тело.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.физика")
public final class ЛучПопадание2D {
    private final ТвёрдоеТело2D тело;
    private final Вектор2 точка;
    private final Вектор2 нормаль;
    private final double расстояние;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public ЛучПопадание2D(ТвёрдоеТело2D тело, Вектор2 точка, Вектор2 нормаль, double расстояние) {
        this.тело = Objects.requireNonNull(тело, "тело");
        this.точка = Objects.requireNonNull(точка, "точка");
        this.нормаль = Objects.requireNonNull(нормаль, "нормаль");
        if (!Double.isFinite(расстояние) || расстояние < 0.0) {
            throw new IllegalArgumentException("Расстояние луча должно быть >= 0: " + расстояние);
        }
        this.расстояние = расстояние;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТвёрдоеТело2D тело() {
        return тело;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор2 точка() {
        return точка;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор2 нормаль() {
        return нормаль;
    }

    public double расстояние() {
        return расстояние;
    }
}
