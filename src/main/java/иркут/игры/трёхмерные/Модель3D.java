package иркут.игры.трёхмерные;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Трёхмерный объект сцены, объединяющий геометрию {@link Сетка3D}, {@link Материал3D} и {@link Преобразование3D}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.трёхмерные")
public final class Модель3D {
    private Сетка3D mesh;
    private Материал3D material;
    private final Преобразование3D transform = new Преобразование3D();
    private boolean visible = true;

    public Модель3D(Сетка3D сетка, Материал3D материал) {
        this.mesh = Objects.requireNonNull(сетка, "сетка");
        this.material = Objects.requireNonNull(материал, "материал");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Сетка3D сетка() { return mesh; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void сетка(Сетка3D сетка) { this.mesh = Objects.requireNonNull(сетка, "сетка"); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Материал3D материал() { return material; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void материал(Материал3D материал) { this.material = Objects.requireNonNull(материал, "материал"); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Преобразование3D преобразование() { return transform; }

    public boolean видима() { return visible; }
    public void видима(boolean значение) { this.visible = значение; }
}
