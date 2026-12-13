package иркут.игры.трёхмерные;

import иркут.математика.Вектор3;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.Цвет;
import иркут.цвета.Цвета;
import java.util.Objects;

/**
 * Направленный или точечный источник освещения трёхмерной сцены.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.трёхмерные")
public final class ИсточникСвета3D {
    private final boolean directional;
    private Вектор3 position = new Вектор3(0f, 10f, 0f);
    private Вектор3 direction = new Вектор3(0f, -1f, 0f);
    private Цвет color = Цвета.БЕЛЫЙ;
    private double intensity = 1.0;

    private ИсточникСвета3D(boolean directional) {
        this.directional = directional;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ИсточникСвета3D направленный(Вектор3 направление, Цвет цвет, double интенсивность) {
        Objects.requireNonNull(направление, "направление");
        ИсточникСвета3D light = new ИсточникСвета3D(true);
        Вектор3 n = направление.нормализовать();
        if (n.длина() == 0f) throw new IllegalArgumentException("Нулевое направление света");
        light.direction = n;
        light.цвет(цвет);
        light.интенсивность(интенсивность);
        return light;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ИсточникСвета3D точечный(Вектор3 позиция, Цвет цвет, double интенсивность) {
        ИсточникСвета3D light = new ИсточникСвета3D(false);
        light.позиция(позиция);
        light.цвет(цвет);
        light.интенсивность(интенсивность);
        return light;
    }

    public boolean направленный_ли() { return directional; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор3 позиция() { return position; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ИсточникСвета3D позиция(Вектор3 позиция) {
        this.position = Objects.requireNonNull(позиция, "позиция");
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор3 направление() { return direction; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Цвет цвет() { return color; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ИсточникСвета3D цвет(Цвет цвет) {
        this.color = Objects.requireNonNull(цвет, "цвет");
        return this;
    }

    public double интенсивность() { return intensity; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ИсточникСвета3D интенсивность(double значение) {
        if (!Double.isFinite(значение) || значение < 0.0) {
            throw new IllegalArgumentException("Интенсивность света >= 0: " + значение);
        }
        this.intensity = значение;
        return this;
    }
}
