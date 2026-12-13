package иркут.математика;
import иркут.рантайм.IrkutMetadata;

public final class ДискретноеКосинусноеПреобразование {
    private ДискретноеКосинусноеПреобразование() {}

    private static void dct1D(double[] src, int srcOff, int stride, double[] dst, int dstOff, int dstStride, int n, boolean inverse) {
        if (!inverse) {
            for (int k = 0; k < n; k++) {
                double s = 0;
                double factor = Math.PI / n * k;
                for (int i = 0; i < n; i++) {
                    s += src[srcOff + i * stride] * Math.cos(factor * (i + 0.5));
                }
                double val = s * Math.sqrt((k == 0 ? 1.0 : 2.0) / n);
                if (!Double.isFinite(val)) {
                    throw new ArithmeticException();
                }
                dst[dstOff + k * dstStride] = val;
            }
        } else {
            double c0 = src[srcOff] / Math.sqrt(n);
            double scale = Math.sqrt(2.0 / n);
            for (int i = 0; i < n; i++) {
                double s = c0;
                double factor = Math.PI / n * (i + 0.5);
                for (int k = 1; k < n; k++) {
                    s += src[srcOff + k * stride] * scale * Math.cos(factor * k);
                }
                if (!Double.isFinite(s)) {
                    throw new ArithmeticException();
                }
                dst[dstOff + i * dstStride] = s;
            }
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор прямое(Вектор x) {
        int n = x.size();
        double[] a = new double[n];
        dct1D(x.raw(), 0, 1, a, 0, 1, n, false);
        return new Вектор(a, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор dct(Вектор x) { return прямое(x); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор обратное(Вектор x) {
        int n = x.size();
        double[] a = new double[n];
        dct1D(x.raw(), 0, 1, a, 0, 1, n, true);
        return new Вектор(a, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор idct(Вектор x) { return обратное(x); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица двумерное(Матрица a, boolean inverse) {
        int n = a.rows();
        int m = a.cols();
        double[] src = a.raw();
        double[] tmp = new double[n * m];
        double[] out = new double[n * m];
        for (int i = 0; i < n; i++) {
            dct1D(src, i * m, 1, tmp, i * m, 1, m, inverse);
        }
        for (int j = 0; j < m; j++) {
            dct1D(tmp, j, m, out, j, m, n, inverse);
        }
        return new Матрица(n, m, out, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица dct2(Матрица a, boolean inverse) { return двумерное(a, inverse); }
}
