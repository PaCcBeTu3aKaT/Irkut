package иркут.игры.трёхмерные;

import иркут.математика.Вектор3;
import иркут.математика.Вектор4;
import иркут.математика.Матрица4;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Перспективная 3D-камера с матрицами вида/проекции, проецированием на экран и трассировкой луча.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.трёхмерные")
public final class Камера3D {
    private Вектор3 position = new Вектор3(0f, 0f, 5f);
    private Вектор3 target = new Вектор3(0f, 0f, 0f);
    private Вектор3 up = new Вектор3(0f, 1f, 0f);
    private double fovDegrees = 60.0;
    private double aspect = 16.0 / 9.0;
    private double near = 0.1;
    private double far = 1000.0;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор3 позиция() { return position; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void позиция(Вектор3 позиция) { this.position = Objects.requireNonNull(позиция, "позиция"); }

    public void позиция(double x, double y, double z) {
        this.position = new Вектор3((float) x, (float) y, (float) z);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор3 цель() { return target; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void смотреть_на(Вектор3 цель, Вектор3 вверх) {
        this.target = Objects.requireNonNull(цель, "цель");
        this.up = Objects.requireNonNull(вверх, "вверх").нормализовать();
    }

    public void смотреть_на(Вектор3 цель) {
        смотреть_на(цель, new Вектор3(0f, 1f, 0f));
    }

    public double угол_обзора() { return fovDegrees; }
    public double соотношение() { return aspect; }
    public double ближняя() { return near; }
    public double дальняя() { return far; }

    public void перспектива(double угол_градусы, double соотношение, double ближняя, double дальняя) {
        if (!(угол_градусы > 0.0 && угол_градусы < 180.0) || !(соотношение > 0.0)
                || !(ближняя > 0.0) || !(дальняя > ближняя)) {
            throw new IllegalArgumentException("Некорректные параметры перспективы");
        }
        this.fovDegrees = угол_градусы;
        this.aspect = соотношение;
        this.near = ближняя;
        this.far = дальняя;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Матрица4 матрица_вида() {
        Вектор3 f = target.вычесть(position).нормализовать();
        if (f.длина() == 0f) {
            f = new Вектор3(0f, 0f, -1f);
        }
        Вектор3 s = f.векторное(up).нормализовать();
        if (s.длина() == 0f) {
            s = new Вектор3(1f, 0f, 0f);
        }
        Вектор3 u = s.векторное(f);
        return new Матрица4(
                new Вектор4(s.getX(), u.getX(), -f.getX(), 0f),
                new Вектор4(s.getY(), u.getY(), -f.getY(), 0f),
                new Вектор4(s.getZ(), u.getZ(), -f.getZ(), 0f),
                new Вектор4(-s.скалярное(position), -u.скалярное(position), f.скалярное(position), 1f)
        );
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Матрица4 матрица_проекции() {
        double f = 1.0 / Math.tan(Math.toRadians(fovDegrees) * 0.5);
        double nf = 1.0 / (near - far);
        return new Матрица4(
                new Вектор4((float) (f / aspect), 0f, 0f, 0f),
                new Вектор4(0f, (float) f, 0f, 0f),
                new Вектор4(0f, 0f, (float) ((far + near) * nf), -1f),
                new Вектор4(0f, 0f, (float) (2.0 * far * near * nf), 0f)
        );
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Матрица4 матрица_камеры() {
        return матрица_проекции().умножить(матрица_вида());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Вектор3 проецировать(Вектор3 мир_точка, int ширина_экрана, int высота_экрана) {
        Objects.requireNonNull(мир_точка, "мир_точка");
        if (ширина_экрана <= 0 || высота_экрана <= 0) {
            throw new IllegalArgumentException("Размеры экрана должны быть положительными");
        }
        Вектор4 clip = матрица_камеры().преобразовать(
                new Вектор4(мир_точка.getX(), мир_точка.getY(), мир_точка.getZ(), 1.0f)
        );
        float w = Math.abs(clip.getW()) < 1e-6f ? 1e-6f : clip.getW();
        double ndcX = clip.getX() / w;
        double ndcY = clip.getY() / w;
        double ndcZ = clip.getZ() / w;
        double sx = (ndcX * 0.5 + 0.5) * ширина_экрана;
        double sy = (0.5 - ndcY * 0.5) * высота_экрана;
        return new Вектор3((float) sx, (float) sy, (float) ndcZ);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Луч3D луч_экрана(double экран_x, double экран_y, int ширина_экрана, int высота_экрана) {
        if (ширина_экрана <= 0 || высота_экрана <= 0) {
            throw new IllegalArgumentException("Размеры экрана должны быть положительными");
        }
        double ndcX = (2.0 * экран_x) / ширина_экрана - 1.0;
        double ndcY = 1.0 - (2.0 * экран_y) / высота_экрана;
        double tanHalf = Math.tan(Math.toRadians(fovDegrees) * 0.5);

        Вектор3 f = target.вычесть(position).нормализовать();
        Вектор3 r = f.векторное(up).нормализовать();
        Вектор3 u = r.векторное(f);

        Вектор3 dir = f
                .сложить(r.умножить((float) (ndcX * tanHalf * aspect)))
                .сложить(u.умножить((float) (ndcY * tanHalf)))
                .нормализовать();
        return new Луч3D(position, dir);
    }
}
