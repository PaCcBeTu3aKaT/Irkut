package иркут.математика;
import иркут.рантайм.IrkutMetadata;

public final class КубическиеСплайны {
    private КубическиеСплайны() {}

    private static int interval(Матрица s, double x) {
        if (s.cols() != 6 || !Double.isFinite(x) || x < s.get(0, 0) || x > s.get(s.rows() - 1, 1)) {
            throw new IllegalArgumentException("Аргумент вне сетки");
        }
        double[] sr = s.raw();
        int l = 0, r = s.rows() - 1;
        while (l < r) {
            int m = (l + r) >>> 1;
            if (x > sr[m * 6 + 1]) l = m + 1;
            else r = m;
        }
        return l;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица естественный(Вектор x, Вектор y) {
        int n = x.size();
        if (n < 2 || y.size() != n) throw new IllegalArgumentException();
        double[] xr = x.raw(), yr = y.raw();
        double[] h = new double[n - 1], s = new double[n - 1], d = new double[n], z = new double[n], m = new double[n];
        for (int i = 0; i < n; i++) {
            if (!Double.isFinite(xr[i]) || !Double.isFinite(yr[i])) throw new IllegalArgumentException();
            if (i > 0) {
                h[i - 1] = xr[i] - xr[i - 1];
                if (!(h[i - 1] > 0 && Double.isFinite(h[i - 1]))) throw new IllegalArgumentException();
                s[i - 1] = (yr[i] - yr[i - 1]) / h[i - 1];
            }
        }
        for (int i = 1; i < n - 1; i++) {
            double q = 2 * (h[i - 1] + h[i]) - h[i - 1] * d[i - 1];
            d[i] = h[i] / q;
            z[i] = (6 * (s[i] - s[i - 1]) - h[i - 1] * z[i - 1]) / q;
        }
        for (int i = n - 2; i > 0; i--) {
            m[i] = z[i] - d[i] * m[i + 1];
        }
        double[] out = new double[(n - 1) * 6];
        for (int i = 0; i < n - 1; i++) {
            int off = i * 6;
            out[off] = xr[i];
            out[off + 1] = xr[i + 1];
            out[off + 2] = yr[i];
            out[off + 3] = s[i] - h[i] * (2 * m[i] + m[i + 1]) / 6;
            out[off + 4] = m[i] / 2;
            out[off + 5] = (m[i + 1] - m[i]) / (6 * h[i]);
        }
        for (double q : out) {
            if (!Double.isFinite(q)) throw new ArithmeticException();
        }
        return new Матрица(n - 1, 6, out, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица natural(Вектор x, Вектор y) { return естественный(x, y); }

    public static double значение(Матрица spline, double x) {
        int off = interval(spline, x) * 6;
        double[] sr = spline.raw();
        double t = x - sr[off];
        return ((sr[off + 5] * t + sr[off + 4]) * t + sr[off + 3]) * t + sr[off + 2];
    }

    public static double evaluate(Матрица spline, double x) { return значение(spline, x); }

    public static double производная(Матрица spline, double x) {
        int off = interval(spline, x) * 6;
        double[] sr = spline.raw();
        double t = x - sr[off];
        return (3 * sr[off + 5] * t + 2 * sr[off + 4]) * t + sr[off + 3];
    }

    public static double derivative(Матрица spline, double x) { return производная(spline, x); }
}
