package иркут.игры.трёхмерные;

import иркут.математика.Вектор3;
import иркут.математика.Вектор4;
import иркут.математика.Матрица4;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Неизменяемый кватернион для трёхмерных вращений без шарнирного замка (gimbal lock).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.трёхмерные")
public final class Кватернион {
    private static final Кватернион IDENTITY = new Кватернион(0.0, 0.0, 0.0, 1.0);

    private final double x;
    private final double y;
    private final double z;
    private final double w;

    public Кватернион(double x, double y, double z, double w) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z) || !Double.isFinite(w)) {
            throw new IllegalArgumentException("Неконечная компонента кватерниона");
        }
        this.x = x;
        this.y = y;
        this.z = z;
        this.w = w;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Кватернион единичный() {
        return IDENTITY;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static Кватернион из_оси_и_угла(Вектор3 ось, double градусы) {
        Objects.requireNonNull(ось, "ось");
        if (!Double.isFinite(градусы)) {
            throw new IllegalArgumentException("Неконечный угол: " + градусы);
        }
        Вектор3 n = ось.нормализовать();
        if (n.длина() == 0.0f) {
            return IDENTITY;
        }
        double half = Math.toRadians(градусы) * 0.5;
        double s = Math.sin(half);
        return new Кватернион(n.getX() * s, n.getY() * s, n.getZ() * s, Math.cos(half)).нормализовать();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Кватернион из_углов_эйлера(double тангаж_градусы, double рыскание_градусы, double крен_градусы) {
        double p = Math.toRadians(тангаж_градусы) * 0.5;
        double y = Math.toRadians(рыскание_градусы) * 0.5;
        double r = Math.toRadians(крен_градусы) * 0.5;
        double cp = Math.cos(p), sp = Math.sin(p);
        double cy = Math.cos(y), sy = Math.sin(y);
        double cr = Math.cos(r), sr = Math.sin(r);
        return new Кватернион(
                sp * cy * cr + cp * sy * sr,
                cp * sy * cr - sp * cy * sr,
                cp * cy * sr - sp * sy * cr,
                cp * cy * cr + sp * sy * sr
        ).нормализовать();
    }

    public double координата_х() { return x; }
    public double координата_у() { return y; }
    public double координата_з() { return z; }
    public double координата_в() { return w; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Кватернион нормализовать() {
        double len = Math.sqrt(x * x + y * y + z * z + w * w);
        if (len == 0.0) {
            return IDENTITY;
        }
        return new Кватернион(x / len, y / len, z / len, w / len);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Кватернион сопряжённый() {
        return new Кватернион(-x, -y, -z, w);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Кватернион умножить(Кватернион другой) {
        Objects.requireNonNull(другой, "другой");
        return new Кватернион(
                w * другой.x + x * другой.w + y * другой.z - z * другой.y,
                w * другой.y - x * другой.z + y * другой.w + z * другой.x,
                w * другой.z + x * другой.y - y * другой.x + z * другой.w,
                w * другой.w - x * другой.x - y * другой.y - z * другой.z
        );
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Вектор3 повернуть(Вектор3 вектор) {
        Objects.requireNonNull(вектор, "вектор");
        Кватернион q = нормализовать();
        double vx = вектор.getX(), vy = вектор.getY(), vz = вектор.getZ();
        double tx = 2.0 * (q.y * vz - q.z * vy);
        double ty = 2.0 * (q.z * vx - q.x * vz);
        double tz = 2.0 * (q.x * vy - q.y * vx);
        return new Вектор3(
                (float) (vx + q.w * tx + (q.y * tz - q.z * ty)),
                (float) (vy + q.w * ty + (q.z * tx - q.x * tz)),
                (float) (vz + q.w * tz + (q.x * ty - q.y * tx))
        );
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Кватернион интерполировать(Кватернион цель, double t) {
        Objects.requireNonNull(цель, "цель");
        if (!Double.isFinite(t) || t < 0.0 || t > 1.0) {
            throw new IllegalArgumentException("Параметр интерполяции должен быть в [0, 1]: " + t);
        }
        Кватернион a = нормализовать();
        Кватернион b = цель.нормализовать();
        double dot = a.x * b.x + a.y * b.y + a.z * b.z + a.w * b.w;
        double bx = b.x, by = b.y, bz = b.z, bw = b.w;
        if (dot < 0.0) {
            dot = -dot;
            bx = -bx; by = -by; bz = -bz; bw = -bw;
        }
        if (dot > 0.9995) {
            return new Кватернион(
                    a.x + t * (bx - a.x),
                    a.y + t * (by - a.y),
                    a.z + t * (bz - a.z),
                    a.w + t * (bw - a.w)
            ).нормализовать();
        }
        double theta0 = Math.acos(Math.min(1.0, dot));
        double theta = theta0 * t;
        double sinTheta = Math.sin(theta);
        double sinTheta0 = Math.sin(theta0);
        double s0 = Math.cos(theta) - dot * sinTheta / sinTheta0;
        double s1 = sinTheta / sinTheta0;
        return new Кватернион(
                s0 * a.x + s1 * bx,
                s0 * a.y + s1 * by,
                s0 * a.z + s1 * bz,
                s0 * a.w + s1 * bw
        ).нормализовать();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Матрица4 в_матрицу() {
        Кватернион q = нормализовать();
        double xx = q.x * q.x, yy = q.y * q.y, zz = q.z * q.z;
        double xy = q.x * q.y, xz = q.x * q.z, yz = q.y * q.z;
        double wx = q.w * q.x, wy = q.w * q.y, wz = q.w * q.z;
        return new Матрица4(
                new Вектор4((float) (1 - 2 * (yy + zz)), (float) (2 * (xy + wz)), (float) (2 * (xz - wy)), 0f),
                new Вектор4((float) (2 * (xy - wz)), (float) (1 - 2 * (xx + zz)), (float) (2 * (yz + wx)), 0f),
                new Вектор4((float) (2 * (xz + wy)), (float) (2 * (yz - wx)), (float) (1 - 2 * (xx + yy)), 0f),
                new Вектор4(0f, 0f, 0f, 1f)
        );
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof Кватернион o
                && Double.compare(x, o.x) == 0 && Double.compare(y, o.y) == 0
                && Double.compare(z, o.z) == 0 && Double.compare(w, o.w) == 0;
    }

    @Override
    public int hashCode() {
        return Objects.hash(x, y, z, w);
    }
}
