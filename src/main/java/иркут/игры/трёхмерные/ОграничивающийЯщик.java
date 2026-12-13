package иркут.игры.трёхмерные;

import иркут.математика.Вектор3;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Трёхмерный выровненный по осям ограничивающий параллелепипед (AABB 3D).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.трёхмерные")
public final class ОграничивающийЯщик {
    private final Вектор3 min;
    private final Вектор3 max;

    public ОграничивающийЯщик(Вектор3 минимум, Вектор3 максимум) {
        Objects.requireNonNull(минимум, "минимум");
        Objects.requireNonNull(максимум, "максимум");
        if (минимум.getX() > максимум.getX() || минимум.getY() > максимум.getY() || минимум.getZ() > максимум.getZ()) {
            throw new IllegalArgumentException("Минимум ящика больше максимума");
        }
        this.min = минимум;
        this.max = максимум;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ОграничивающийЯщик из_центра(Вектор3 центр, Вектор3 размер) {
        Objects.requireNonNull(центр, "центр");
        Objects.requireNonNull(размер, "размер");
        if (размер.getX() < 0 || размер.getY() < 0 || размер.getZ() < 0) {
            throw new IllegalArgumentException("Размер ящика не может быть отрицательным");
        }
        Вектор3 half = размер.умножить(0.5f);
        return new ОграничивающийЯщик(центр.вычесть(half), центр.сложить(half));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор3 минимум() { return min; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор3 максимум() { return max; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор3 центр() {
        return min.сложить(max).умножить(0.5f);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор3 размер() {
        return max.вычесть(min);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean содержит(Вектор3 точка) {
        Objects.requireNonNull(точка, "точка");
        return точка.getX() >= min.getX() && точка.getX() <= max.getX()
                && точка.getY() >= min.getY() && точка.getY() <= max.getY()
                && точка.getZ() >= min.getZ() && точка.getZ() <= max.getZ();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean пересекает(ОграничивающийЯщик другой) {
        Objects.requireNonNull(другой, "другой");
        return min.getX() <= другой.max.getX() && max.getX() >= другой.min.getX()
                && min.getY() <= другой.max.getY() && max.getY() >= другой.min.getY()
                && min.getZ() <= другой.max.getZ() && max.getZ() >= другой.min.getZ();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ОграничивающийЯщик расширить(Вектор3 точка) {
        Objects.requireNonNull(точка, "точка");
        return new ОграничивающийЯщик(
                new Вектор3(Math.min(min.getX(), точка.getX()), Math.min(min.getY(), точка.getY()), Math.min(min.getZ(), точка.getZ())),
                new Вектор3(Math.max(max.getX(), точка.getX()), Math.max(max.getY(), точка.getY()), Math.max(max.getZ(), точка.getZ()))
        );
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ОграничивающийЯщик объединить(ОграничивающийЯщик другой) {
        Objects.requireNonNull(другой, "другой");
        return расширить(другой.min).расширить(другой.max);
    }
}
