package иркут.математика;

public final class РазложениеLDLT {
    private РазложениеLDLT() {}

    @иркут.рантайм.IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица факторы(Матрица a) {
        int n = a.rows();
        if (n != a.cols()) {
            throw new IllegalArgumentException();
        }
        double[] ar = a.raw();
        double[] l = new double[n * n];
        for (int i = 0; i < n; i++) {
            int iOff = i * n;
            for (int j = 0; j < i; j++) {
                int jOff = j * n;
                double s = ar[iOff + j];
                if (s != ar[jOff + i]) {
                    throw new IllegalArgumentException("Несимметричная матрица");
                }
                for (int k = 0; k < j; k++) {
                    s -= l[iOff + k] * l[jOff + k] * l[k * n + k];
                }
                l[iOff + j] = s / l[jOff + j];
            }
            double d = ar[iOff + i];
            for (int k = 0; k < i; k++) {
                double lik = l[iOff + k];
                d -= lik * lik * l[k * n + k];
            }
            if (d == 0 || !Double.isFinite(d)) {
                throw new ArithmeticException("Нужна перестановка");
            }
            l[iOff + i] = d;
        }
        return new Матрица(n, n, l, true);
    }

    @иркут.рантайм.IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица factor(Матрица a) { return факторы(a); }

    @иркут.рантайм.IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор решить(Матрица a, Вектор b) {
        Матрица lMat = factor(a);
        int n = lMat.rows();
        if (b.size() != n) {
            throw new IllegalArgumentException();
        }
        double[] l = lMat.raw();
        double[] x = b.data();
        for (int i = 0; i < n; i++) {
            int iOff = i * n;
            double s = x[i];
            for (int j = 0; j < i; j++) {
                s -= l[iOff + j] * x[j];
            }
            x[i] = s;
        }
        for (int i = 0; i < n; i++) {
            x[i] /= l[i * n + i];
        }
        for (int i = n - 1; i >= 0; i--) {
            double s = x[i];
            for (int j = i + 1; j < n; j++) {
                s -= l[j * n + i] * x[j];
            }
            x[i] = s;
        }
        return new Вектор(x, true);
    }

    @иркут.рантайм.IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор solve(Матрица a, Вектор b) { return решить(a, b); }
}
