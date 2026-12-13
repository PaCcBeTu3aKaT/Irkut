package иркут.математика;
import иркут.рантайм.IrkutMetadata;

public final class РазложениеХолецкого {
    private РазложениеХолецкого() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица разложить(Матрица a) {
        int n = a.rows();
        if (a.cols() != n) {
            throw new IllegalArgumentException();
        }
        double[] ar = a.raw();
        double[] l = new double[n * n];
        for (int i = 0; i < n; i++) {
            int iOff = i * n;
            for (int j = 0; j <= i; j++) {
                double x = ar[iOff + j];
                int jOff = j * n;
                if (!Double.isFinite(x) || x != ar[jOff + i]) {
                    throw new IllegalArgumentException("Симметричная конечная матрица");
                }
                for (int k = 0; k < j; k++) {
                    x -= l[iOff + k] * l[jOff + k];
                }
                if (i == j) {
                    if (!(x > 0)) {
                        throw new ArithmeticException("Не положительно определена");
                    }
                    l[iOff + i] = Math.sqrt(x);
                } else {
                    l[iOff + j] = x / l[jOff + j];
                }
            }
        }
        return new Матрица(n, n, l, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица factor(Матрица a) { return разложить(a); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор решить(Матрица a, Вектор b) {
        Матрица lMat = factor(a);
        int n = lMat.rows();
        if (b.size() != n) {
            throw new IllegalArgumentException();
        }
        double[] l = lMat.raw();
        double[] x = b.data();
        for(double q:x)if(!Double.isFinite(q))throw new IllegalArgumentException("Неконечная правая часть");
        for (int i = 0; i < n; i++) {
            int iOff = i * n;
            double s = x[i];
            for (int j = 0; j < i; j++) {
                s -= l[iOff + j] * x[j];
            }
            x[i] = иркут.наука.внутреннее.Ядро.checkedFinite(s / l[iOff + i],"Переполнение прямой подстановки");
        }
        for (int i = n - 1; i >= 0; i--) {
            double s = x[i];
            for (int j = i + 1; j < n; j++) {
                s -= l[j * n + i] * x[j];
            }
            x[i] = иркут.наука.внутреннее.Ядро.checkedFinite(s / l[i * n + i],"Переполнение обратной подстановки");
        }
        return new Вектор(x, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор solve(Матрица a, Вектор b) { return решить(a, b); }
}
