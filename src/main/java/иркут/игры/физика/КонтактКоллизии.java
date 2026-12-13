package иркут.игры.физика;

import иркут.математика.Вектор2;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Информация о контакте двух твёрдых тел при столкновении или пересечении триггера.
 * Нормаль направлена от {@code тело_а} к {@code тело_б}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.физика")
public final class КонтактКоллизии {
    private final ТвёрдоеТело2D тело_а;
    private final ТвёрдоеТело2D тело_б;
    private final Вектор2 нормаль;
    private final double глубина;
    private final Вектор2 точка;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public КонтактКоллизии(ТвёрдоеТело2D тело_а, ТвёрдоеТело2D тело_б, Вектор2 нормаль, double глубина, Вектор2 точка) {
        this.тело_а = Objects.requireNonNull(тело_а, "тело_а");
        this.тело_б = Objects.requireNonNull(тело_б, "тело_б");
        this.нормаль = Objects.requireNonNull(нормаль, "нормаль");
        this.точка = Objects.requireNonNull(точка, "точка");
        if (!Double.isFinite(глубина) || глубина < 0.0) {
            throw new IllegalArgumentException("Глубина проникновения должна быть >= 0: " + глубина);
        }
        this.глубина = глубина;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТвёрдоеТело2D тело_а() {
        return тело_а;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТвёрдоеТело2D тело_б() {
        return тело_б;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор2 нормаль() {
        return нормаль;
    }

    public double глубина() {
        return глубина;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор2 точка() {
        return точка;
    }

    public boolean триггерный() {
        return тело_а.триггер() || тело_б.триггер();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean содержит(ТвёрдоеТело2D тело) {
        Objects.requireNonNull(тело, "тело");
        return тело_а == тело || тело_б == тело;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ТвёрдоеТело2D другое(ТвёрдоеТело2D тело) {
        Objects.requireNonNull(тело, "тело");
        if (тело == тело_а) {
            return тело_б;
        }
        if (тело == тело_б) {
            return тело_а;
        }
        throw new IllegalArgumentException("Тело не участвует в данном контакте");
    }
}
