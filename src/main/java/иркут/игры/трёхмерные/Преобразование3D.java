package иркут.игры.трёхмерные;

import иркут.математика.Вектор3;
import иркут.математика.Вектор4;
import иркут.математика.Матрица4;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Трёхмерное преобразование объекта (позиция, кватернион поворота, масштаб и матрица модели).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.трёхмерные")
public final class Преобразование3D {
    private Преобразование3D parent;
    private Вектор3 position = new Вектор3(0f, 0f, 0f);
    private Кватернион rotation = Кватернион.единичный();
    private Вектор3 scale = new Вектор3(1f, 1f, 1f);

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор3 позиция() { return position; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void положение(Вектор3 позиция) {
        this.position = Objects.requireNonNull(позиция, "позиция");
    }

    public void положение(double x, double y, double z) {
        this.position = new Вектор3((float) x, (float) y, (float) z);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void сдвинуть(Вектор3 смещение) {
        this.position = this.position.сложить(Objects.requireNonNull(смещение, "смещение"));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Кватернион поворот() { return rotation; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void поворот(Кватернион поворот) {
        this.rotation = Objects.requireNonNull(поворот, "поворот").нормализовать();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void повернуть(Кватернион дельта) {
        this.rotation = Objects.requireNonNull(дельта, "дельта").умножить(this.rotation).нормализовать();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор3 масштаб() { return scale; }

    public void масштаб(double единый) {
        масштаб(единый, единый, единый);
    }

    public void масштаб(double sx, double sy, double sz) {
        if (sx == 0 || sy == 0 || sz == 0 || !Double.isFinite(sx) || !Double.isFinite(sy) || !Double.isFinite(sz)) {
            throw new IllegalArgumentException("Некорректный 3D-масштаб");
        }
        this.scale = new Вектор3((float) sx, (float) sy, (float) sz);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор3 вперёд() { return rotation.повернуть(new Вектор3(0f, 0f, -1f)).нормализовать(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор3 вправо() { return rotation.повернуть(new Вектор3(1f, 0f, 0f)).нормализовать(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор3 вверх() { return rotation.повернуть(new Вектор3(0f, 1f, 0f)).нормализовать(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Матрица4 матрица() {
        Матрица4 rot = rotation.в_матрицу();
        Вектор4 c0 = rot.getC0().умножить(scale.getX());
        Вектор4 c1 = rot.getC1().умножить(scale.getY());
        Вектор4 c2 = rot.getC2().умножить(scale.getZ());
        Вектор4 c3 = new Вектор4(position.getX(), position.getY(), position.getZ(), 1.0f);
        return new Матрица4(c0, c1, c2, c3);
    }
    /** Родитель преобразования; null означает корень. Локальная матрица не изменяется. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nullable")
    public Преобразование3D родитель() { return parent; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nullable")
    public void родитель(Преобразование3D значение) {
        int depth = 0;
        for (var p = значение; p != null; p = p.parent) {
            if (p == this || ++depth > 1024) throw new IllegalArgumentException("Цикл или слишком глубокая иерархия");
        }
        parent = значение;
    }

    /** Мировая матрица с учётом всех предков, включая неравномерный масштаб. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Матрица4 мировая_матрица() {
        var result = матрица(); int depth = 0;
        for (var p = parent; p != null; p = p.parent) {
            if (++depth > 1024) throw new IllegalStateException("Слишком глубокая иерархия");
            result = p.матрица().умножить(result);
        }
        return result;
    }
}
