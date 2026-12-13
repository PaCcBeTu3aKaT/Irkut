package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.наука.внутреннее.*;
import java.util.*;

public final class МетодЛанцоша {
    private МетодЛанцоша() {}
    private static void require(boolean ok) { Ядро.require(ok); }
    private static void finite(double... a) { Ядро.finite(a); }

    private static Object[] runFlat(Матрица a, Вектор seed, int count) {
        int n = a.rows();
        require(a.cols() == n && seed.size() == n && count > 0 && count <= n);
        double[] ar = a.raw();
        for (int i = 0; i < n; i++) {
            int iOff = i * n;
            for (int j = 0; j < n; j++) {
                double v = ar[iOff + j];
                finite(v);
                require(v == ar[j * n + i]);
            }
        }
        double[] q = new double[count * n];
        double[] t = new double[count * count];
        double[] seedNorm = seed.нормализовать().raw();
        System.arraycopy(seedNorm, 0, q, 0, n);
        double[] z = new double[n];
        int m = count;
        for (int k = 0; k < count; k++) {
            int kOff = k * n;
            for (int i = 0; i < n; i++) {
                int aRow = i * n;
                double sum = 0;
                for (int j = 0; j < n; j++) {
                    sum += ar[aRow + j] * q[kOff + j];
                }
                z[i] = sum;
            }
            double alpha = 0;
            for (int i = 0; i < n; i++) {
                alpha += z[i] * q[kOff + i];
            }
            t[k * count + k] = alpha;
            double prevBeta = k == 0 ? 0 : t[k * count + (k - 1)];
            int prevOff = (k - 1) * n;
            for (int i = 0; i < n; i++) {
                z[i] -= alpha * q[kOff + i] + (k == 0 ? 0 : prevBeta * q[prevOff + i]);
            }
            for (int pass = 0; pass < 2; pass++) {
                for (int j = 0; j <= k; j++) {
                    int jOff = j * n;
                    double p = 0;
                    for (int i = 0; i < n; i++) {
                        p += q[jOff + i] * z[i];
                    }
                    for (int i = 0; i < n; i++) {
                        z[i] -= p * q[jOff + i];
                    }
                }
            }
            if (k + 1 < count) {
                double beta = Ядро.norm(z);
                if (beta <= Math.ulp(1.0) * Math.max(Math.abs(alpha), Math.abs(prevBeta)) * n) {
                    m = k + 1;
                    break;
                }
                t[k * count + k + 1] = beta;
                t[(k + 1) * count + k] = beta;
                int nextOff = (k + 1) * n;
                for (int i = 0; i < n; i++) {
                    q[nextOff + i] = z[i] / beta;
                }
            }
        }
        double[] tr = new double[m * m];
        for (int i = 0; i < m; i++) {
            System.arraycopy(t, i * count, tr, i * m, m);
        }
        double[] basis = new double[n * m];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < m; j++) {
                basis[i * m + j] = q[j * n + i];
            }
        }
        return new Object[]{m, tr, basis};
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица проекция(Матрица a, Вектор seed, int count) {
        Object[] res = runFlat(a, seed, count);
        int m = (Integer) res[0];
        return new Матрица(m, m, (double[]) res[1], true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица projection(Матрица a, Вектор seed, int count) { return проекция(a, seed, count); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица базис(Матрица a, Вектор seed, int count) {
        Object[] res = runFlat(a, seed, count);
        int m = (Integer) res[0];
        return new Матрица(a.rows(), m, (double[]) res[2], true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица basis(Матрица a, Вектор seed, int count) { return базис(a, seed, count); }
}
