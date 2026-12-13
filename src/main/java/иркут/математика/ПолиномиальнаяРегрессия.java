package иркут.математика;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;

public final class ПолиномиальнаяРегрессия {
    private ПолиномиальнаяРегрессия() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор коэффициенты(Вектор x, Вектор y, int degree) {
        int n = x.size();
        Ядро.require(n == y.size() && degree >= 0 && degree < n);
        double[] xr = x.raw();
        double[] yr = y.raw();
        Ядро.finite(xr);
        Ядро.finite(yr);
        int cols = degree + 1;
        double[] a = new double[n * cols];
        for (int i = 0; i < n; i++) {
            int off = i * cols;
            a[off] = 1.0;
            double xi = xr[i];
            for (int j = 1; j <= degree; j++) {
                a[off + j] = Ядро.checkedFinite(a[off + j - 1] * xi, "Переполнение");
            }
        }
        return РазложениеQR.leastSquares(new Матрица(n, cols, a, true), y);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор fit(Вектор x, Вектор y, int degree) { return коэффициенты(x, y, degree); }
}
