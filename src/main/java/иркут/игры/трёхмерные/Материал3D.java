package иркут.игры.трёхмерные;

import иркут.рантайм.IrkutMetadata;
import иркут.цвета.Цвет;
import иркут.цвета.Цвета;
import иркут.изображения.Изображение;
import java.util.Objects;

/**
 * Описание материала трёхмерной модели (цвет, шероховатость, металличность, свечение).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.трёхмерные")
public final class Материал3D {
    private Цвет color = Цвета.БЕЛЫЙ;
    private double roughness = 0.5;
    private double metallic = 0.0;
    private Цвет emissive = Цвета.ЧЁРНЫЙ;
    private boolean doubleSided;
    private Изображение texture;
    private РежимАдресацииТекстуры wrapU=РежимАдресацииТекстуры.КРАЙ,wrapV=РежимАдресацииТекстуры.КРАЙ;
    private ФильтрацияТекстуры3D filter=ФильтрацияТекстуры3D.БЛИЖАЙШАЯ;
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РежимАдресацииТекстуры адресация_горизонтальная(){return wrapU;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public РежимАдресацииТекстуры адресация_вертикальная(){return wrapV;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public Материал3D адресация(РежимАдресацииТекстуры u,РежимАдресацииТекстуры v){Objects.requireNonNull(u);Objects.requireNonNull(v);wrapU=u;wrapV=v;return this;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public ФильтрацияТекстуры3D фильтрация(){return filter;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public Материал3D фильтрация(ФильтрацияТекстуры3D значение){filter=Objects.requireNonNull(значение);return this;}


    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Материал3D по_умолчанию() {
        return new Материал3D();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static Материал3D цветной(Цвет цвет) {
        return new Материал3D().цвет(цвет);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Цвет цвет() { return color; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Материал3D цвет(Цвет цвет) {
        this.color = Objects.requireNonNull(цвет, "цвет");
        return this;
    }

    public double шероховатость() { return roughness; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Материал3D шероховатость(double значение) {
        if (!Double.isFinite(значение) || значение < 0.0 || значение > 1.0) {
            throw new IllegalArgumentException("Шероховатость должна быть в [0, 1]");
        }
        this.roughness = значение;
        return this;
    }

    public double металличность() { return metallic; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Материал3D металличность(double значение) {
        if (!Double.isFinite(значение) || значение < 0.0 || значение > 1.0) {
            throw new IllegalArgumentException("Металличность должна быть в [0, 1]");
        }
        this.metallic = значение;
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Цвет свечение() { return emissive; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Материал3D свечение(Цвет цвет) {
        this.emissive = Objects.requireNonNull(цвет, "цвет");
        return this;
    }

    public boolean двусторонний() { return doubleSided; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Материал3D двусторонний(boolean значение) {
        this.doubleSided = значение;
        return this;
    }
    public boolean есть_текстура() { return texture != null; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Материал3D текстура(Изображение изображение) {
        texture=Objects.requireNonNull(изображение,"изображение").копия();return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nullable")
    public Изображение текстура() { return texture==null?null:texture.копия(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Материал3D без_текстуры() { texture=null;return this; }

    Изображение rawTexture() { return texture; }
}
