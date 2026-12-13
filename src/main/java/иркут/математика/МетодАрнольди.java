package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.наука.внутреннее.*;
import java.util.*;

public final class МетодАрнольди {
    private МетодАрнольди() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица basis(Матрица a, Вектор initial, int dimension, double tolerance) {
        int n = a.rows();
        if (a.cols() != n || initial.size() != n || dimension < 1 || dimension > n || !(tolerance > 0)) {
            throw new IllegalArgumentException();
        }
        double[] ar = a.raw();
        double[] x = initial.raw();
        double norm = Ядро.norm(x);
        if (!(norm > 0 && Double.isFinite(norm))) {
            throw new IllegalArgumentException();
        }
        double[] q = new double[dimension * n];
        for (int i = 0; i < n; i++) {
            q[i] = x[i] / norm;
        }
        double[] z = new double[n];
        int k = 1;
        for (; k < dimension; k++) {
            int prevOff = (k - 1) * n;
            Arrays.fill(z, 0.0);
            for (int i = 0; i < n; i++) {
                int aRow = i * n;
                double sum = 0;
                for (int j = 0; j < n; j++) {
                    sum += ar[aRow + j] * q[prevOff + j];
                }
                z[i] = sum;
            }
            for (int pass = 0; pass < 2; pass++) {
                for (int j = 0; j < k; j++) {
                    int jOff = j * n;
                    double d = 0;
                    for (int i = 0; i < n; i++) {
                        d = Math.fma(z[i], q[jOff + i], d);
                    }
                    for (int i = 0; i < n; i++) {
                        z[i] -= d * q[jOff + i];
                    }
                }
            }
            norm = Ядро.norm(z);
            if (!Double.isFinite(norm)) {
                throw new ArithmeticException();
            }
            if (norm <= tolerance) {
                break;
            }
            int kOff = k * n;
            for (int i = 0; i < n; i++) {
                q[kOff + i] = z[i] / norm;
            }
        }
        double[] out = new double[n * k];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < k; j++) {
                out[i * k + j] = q[j * n + i];
            }
        }
        return new Матрица(n, k, out, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица базис(Матрица a, Вектор initial, int dimension, double tolerance) {
        return basis(a, initial, dimension, tolerance);
    }
}
