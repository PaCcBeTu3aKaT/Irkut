package иркут.математика;
import иркут.рантайм.IrkutMetadata;

public final class ГрафовыеЛапласианы {
    private ГрафовыеЛапласианы() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица laplacian(Матрица a) {
        int n = a.rows();
        if (a.cols() != n) {
            throw new IllegalArgumentException();
        }
        double[] ar = a.raw();
        double[] l = new double[n * n];
        for (int i = 0; i < n; i++) {
            int iOff = i * n;
            double diag = 0;
            for (int j = 0; j < n; j++) {
                double w = ar[iOff + j];
                if (!(w >= 0 && Double.isFinite(w) && w == ar[j * n + i]) || i == j && w != 0) {
                    throw new IllegalArgumentException();
                }
                if (i != j) {
                    l[iOff + j] = -w;
                    diag += w;
                }
            }
            l[iOff + i] = diag;
        }
        return new Матрица(n, n, l, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица лапласиан(Матрица a) { return laplacian(a); }
}
