package иркут.игры;

import иркут.математика.Вектор2;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Неизменяемый двумерный выровненный по осям прямоугольник (AABB).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public final class Прямоугольник {
    private final double x;
    private final double y;
    private final double width;
    private final double height;

    public Прямоугольник(double x, double y, double ширина, double высота) {
        this.x = конечное(x, "x");
        this.y = конечное(y, "y");
        this.width = неотрицательное(ширина, "ширина");
        this.height = неотрицательное(высота, "высота");
    }

    static double конечное(double value, String name) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("Неконечное значение '" + name + "': " + value);
        }
        return value;
    }

    static double неотрицательное(double value, String name) {
        конечное(value, name);
        if (value < 0) {
            throw new IllegalArgumentException("Отрицательное значение '" + name + "': " + value);
        }
        return value;
    }

    static double положительное(double value, String name) {
        конечное(value, name);
        if (value <= 0) {
            throw new IllegalArgumentException("Ожидается положительное значение '" + name + "': " + value);
        }
        return value;
    }

    static double единичное(double value, String name) {
        конечное(value, name);
        if (value < 0 || value > 1) {
            throw new IllegalArgumentException("Ожидается значение в [0, 1] для '" + name + "': " + value);
        }
        return value;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Прямоугольник создать(double x, double y, double ширина, double высота) {
        return new Прямоугольник(x, y, ширина, высота);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Прямоугольник из_центра(double центр_x, double центр_y, double ширина, double высота) {
        конечное(центр_x, "центр_x");
        конечное(центр_y, "центр_y");
        double w = неотрицательное(ширина, "ширина");
        double h = неотрицательное(высота, "высота");
        return new Прямоугольник(центр_x - w * 0.5, центр_y - h * 0.5, w, h);
    }

    public double лево() { return x; }
    public double верх() { return y; }
    public double право() { return x + width; }
    public double низ() { return y + height; }
    public double ширина() { return width; }
    public double высота() { return height; }
    public boolean пустой() { return width == 0 || height == 0; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор2 центр() {
        return new Вектор2((float) (x + width * 0.5), (float) (y + height * 0.5));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор2 размер() {
        return new Вектор2((float) width, (float) height);
    }

    public boolean содержит(double px, double py) {
        конечное(px, "px");
        конечное(py, "py");
        return px >= x && px <= x + width && py >= y && py <= y + height;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean содержит(Вектор2 точка) {
        Objects.requireNonNull(точка, "точка");
        return содержит(точка.getX(), точка.getY());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean пересекает(Прямоугольник другой) {
        Objects.requireNonNull(другой, "другой");
        return x < другой.право() && право() > другой.x
                && y < другой.низ() && низ() > другой.y;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public Прямоугольник пересечение(Прямоугольник другой) {
        Objects.requireNonNull(другой, "другой");
        double nx = Math.max(x, другой.x);
        double ny = Math.max(y, другой.y);
        double nr = Math.min(право(), другой.право());
        double nb = Math.min(низ(), другой.низ());
        if (nr <= nx || nb <= ny) {
            return null;
        }
        return new Прямоугольник(nx, ny, nr - nx, nb - ny);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Прямоугольник объединить(Прямоугольник другой) {
        Objects.requireNonNull(другой, "другой");
        double nx = Math.min(x, другой.x);
        double ny = Math.min(y, другой.y);
        double nr = Math.max(право(), другой.право());
        double nb = Math.max(низ(), другой.низ());
        return new Прямоугольник(nx, ny, nr - nx, nb - ny);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Прямоугольник сдвинуть(double dx, double dy) {
        конечное(dx, "dx");
        конечное(dy, "dy");
        return new Прямоугольник(x + dx, y + dy, width, height);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Прямоугольник расширить(double dx, double dy) {
        double nw = Math.max(0.0, width + 2.0 * конечное(dx, "dx"));
        double nh = Math.max(0.0, height + 2.0 * конечное(dy, "dy"));
        return new Прямоугольник(x - dx, y - dy, nw, nh);
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof Прямоугольник other
                && Double.compare(x, other.x) == 0
                && Double.compare(y, other.y) == 0
                && Double.compare(width, other.width) == 0
                && Double.compare(height, other.height) == 0;
    }

    @Override
    public int hashCode() {
        int h = Double.hashCode(x);
        h = 31 * h + Double.hashCode(y);
        h = 31 * h + Double.hashCode(width);
        h = 31 * h + Double.hashCode(height);
        return h;
    }

    @Override
    public String toString() {
        return "Прямоугольник[" + x + ", " + y + ", " + width + "x" + height + "]";
    }
}
