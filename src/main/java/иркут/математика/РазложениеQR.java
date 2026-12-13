package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.наука.внутреннее.*;

public final class РазложениеQR {
    private РазложениеQR() {}

    private static void require(boolean ok) { Ядро.require(ok); }
    private static void finite(double... a) { Ядро.finite(a); }

    private static double[][] factorFlat(Матрица a, boolean needQ) {
        int m = a.rows();
        int n = a.cols();
        double[] r = a.data();
        finite(r);
        double[] q = needQ ? new double[m * m] : null;
        if (q != null) {
            for (int i = 0; i < m; i++) {
                q[i * m + i] = 1.0;
            }
        }
        double[] u = new double[m];
        int limit = Math.min(m, n);
        for (int k = 0; k < limit; k++) {
            double s = 0;
            for (int i = k; i < m; i++) {
                s = Math.max(s, Math.abs(r[i * n + k]));
            }
            if (s == 0) {
                continue;
            }
            int len = m - k;
            double z = 0;
            for (int i = 0; i < len; i++) {
                double v = r[(k + i) * n + k] / s;
                u[i] = v;
                z = Math.hypot(z, v);
            }
            u[0] += Math.copySign(z, u[0]);
            double un = 0;
            for (int i = 0; i < len; i++) {
                un = Math.hypot(un, u[i]);
            }
            for (int i = 0; i < len; i++) {
                u[i] /= un;
            }
            for (int j = k; j < n; j++) {
                double p = 0;
                for (int i = 0; i < len; i++) {
                    p += u[i] * r[(k + i) * n + j];
                }
                double scale = 2.0 * p;
                for (int i = 0; i < len; i++) {
                    r[(k + i) * n + j] -= scale * u[i];
                }
            }
            if (q != null) {
                for (int i = 0; i < m; i++) {
                    int rowOff = i * m + k;
                    double p = 0;
                    for (int j = 0; j < len; j++) {
                        p += q[rowOff + j] * u[j];
                    }
                    double scale = 2.0 * p;
                    for (int j = 0; j < len; j++) {
                        q[rowOff + j] -= scale * u[j];
                    }
                }
            }
            for (int i = k + 1; i < m; i++) {
                r[i * n + k] = 0.0;
            }
        }
        return new double[][]{q, r};
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица ортогональная(Матрица a) {
        return new Матрица(a.rows(), a.rows(), factorFlat(a, true)[0], true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица q(Матрица a) { return ортогональная(a); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица треугольная(Матрица a) {
        return new Матрица(a.rows(), a.cols(), factorFlat(a, false)[1], true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица r(Матрица a) { return треугольная(a); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор наименьшие_квадраты(Матрица a, Вектор b) {
        int m = a.rows();
        int n = a.cols();
        require(m == b.size() && m >= n);
        double maxAbs = Ядро.maxAbs(a.raw());
        double[][] f = factorFlat(a, true);
        double[] q = f[0];
        double[] r = f[1];
        double[] br = b.raw();
        double[] x = new double[n];
        for (int i = 0; i < n; i++) {
            double sum = 0;
            for (int j = 0; j < m; j++) {
                sum += q[j * m + i] * br[j];
            }
            x[i] = sum;
        }
        double tol = Math.ulp(1.0) * Math.max(m, n) * maxAbs;
        for (int i = n - 1; i >= 0; i--) {
            double s = x[i];
            int rowOff = i * n;
            for (int j = i + 1; j < n; j++) {
                s -= r[rowOff + j] * x[j];
            }
            double diag = r[rowOff + i];
            if (Math.abs(diag) <= tol) {
                throw new ArithmeticException("Недостаточный ранг");
            }
            x[i] = s / diag;
        }
        finite(x);
        return new Вектор(x, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор leastSquares(Матрица a, Вектор b) { return наименьшие_квадраты(a, b); }
}
