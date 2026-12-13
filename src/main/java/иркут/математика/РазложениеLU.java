package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;

public final class РазложениеLU {
    private final double[] lu;
    private final int[] p;
    private final int n;
    private final int sign;

    private РазложениеLU(Матрица a) {
        this.n = a.rows();
        Ядро.require(a.cols() == n);
        this.lu = a.data();
        Ядро.finite(lu);
        this.p = new int[n];
        for (int i = 0; i < n; i++) {
            p[i] = i;
        }
        int s = 1;
        double[] rowBuf = new double[n];
        for (int k = 0; k < n; k++) {
            Ядро.cancel();
            int q = k;
            double best = Math.abs(lu[k * n + k]);
            for (int i = k + 1; i < n; i++) {
                double cand = Math.abs(lu[i * n + k]);
                if (cand > best) {
                    best = cand;
                    q = i;
                }
            }
            if (lu[q * n + k] == 0) {
                throw new ArithmeticException("Вырожденная матрица");
            }
            if (q != k) {
                System.arraycopy(lu, k * n, rowBuf, 0, n);
                System.arraycopy(lu, q * n, lu, k * n, n);
                System.arraycopy(rowBuf, 0, lu, q * n, n);
                int z = p[k];
                p[k] = p[q];
                p[q] = z;
                s = -s;
            }
            int kOff = k * n;
            double diag = lu[kOff + k];
            for (int i = k + 1; i < n; i++) {
                int iOff = i * n;
                double mult = lu[iOff + k] / diag;
                lu[iOff + k] = mult;
                for (int j = k + 1; j < n; j++) {
                    double v = lu[iOff + j] - mult * lu[kOff + j];
                    if (!Double.isFinite(v)) {
                        throw new IllegalArgumentException("Параметры");
                    }
                    lu[iOff + j] = v;
                }
            }
        }
        this.sign = s;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static РазложениеLU факторизация(Матрица a) { return new РазложениеLU(a); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static РазложениеLU factor(Матрица a) { return факторизация(a); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор решить(Вектор b) {
        Ядро.require(b.size() == n);
        double[] br = b.raw();
        Ядро.finite(br);
        double[] x = new double[n];
        for (int i = 0; i < n; i++) {
            double s = br[p[i]];
            int iOff = i * n;
            for (int j = 0; j < i; j++) {
                s -= lu[iOff + j] * x[j];
            }
            x[i] = s;
        }
        for (int i = n - 1; i >= 0; i--) {
            double s = x[i];
            int iOff = i * n;
            for (int j = i + 1; j < n; j++) {
                s -= lu[iOff + j] * x[j];
            }
            x[i] = s / lu[iOff + i];
        }
        Ядро.finite(x);
        return new Вектор(x, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор solve(Вектор b) { return решить(b); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Матрица нижняя() {
        double[] a = new double[n * n];
        for (int i = 0; i < n; i++) {
            int iOff = i * n;
            a[iOff + i] = 1.0;
            System.arraycopy(lu, iOff, a, iOff, i);
        }
        return new Матрица(n, n, a, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Матрица lower() { return нижняя(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Матрица верхняя() {
        double[] a = new double[n * n];
        for (int i = 0; i < n; i++) {
            int iOff = i * n;
            System.arraycopy(lu, iOff + i, a, iOff + i, n - i);
        }
        return new Матрица(n, n, a, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Матрица upper() { return верхняя(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор перестановка() {
        double[] out = new double[n];
        for (int i = 0; i < n; i++) {
            out[i] = p[i];
        }
        return new Вектор(out, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Вектор permutation() { return перестановка(); }

    public double определитель() {
        BigDecimal x = BigDecimal.valueOf(sign);
        for (int i = 0; i < n; i++) {
            x = x.multiply(new BigDecimal(lu[i * n + i]));
        }
        return x.doubleValue();
    }

    public double determinant() { return определитель(); }
}
