package иркут.математика;

public final class ГеометрияСимплексов {
    private ГеометрияСимплексов() {}

    public static double объём(Матрица vertices) {
        int d = vertices.cols();
        if (vertices.rows() != d + 1) throw new IllegalArgumentException();
        double[] vr = vertices.raw();
        double[] a = new double[d * d];
        for (int i = 0; i < d; i++) {
            int rowOff = (i + 1) * d;
            int aOff = i * d;
            for (int j = 0; j < d; j++) {
                a[aOff + j] = vr[rowOff + j] - vr[j];
            }
        }
        double v = 1;
        for (int i = 0; i < d; i++) {
            int k = i;
            for (int j = i + 1; j < d; j++) {
                if (Math.abs(a[j * d + i]) > Math.abs(a[k * d + i])) k = j;
            }
            if (a[k * d + i] == 0) return 0;
            if (k != i) {
                for (int z = i; z < d; z++) {
                    double tmp = a[k * d + z];
                    a[k * d + z] = a[i * d + z];
                    a[i * d + z] = tmp;
                }
            }
            double diag = a[i * d + i];
            v *= Math.abs(diag) / (i + 1);
            for (int j = i + 1; j < d; j++) {
                double q = a[j * d + i] / diag;
                for (int z = i + 1; z < d; z++) {
                    a[j * d + z] -= q * a[i * d + z];
                }
            }
        }
        return v;
    }

    public static double volume(Матрица vertices) { return объём(vertices); }

    @иркут.рантайм.IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор барицентрические(Матрица vertices, Вектор point) {
        int d = vertices.cols();
        if (vertices.rows() != d + 1 || point.size() != d) throw new IllegalArgumentException();
        double[] vr = vertices.raw();
        double[] pr = point.raw();
        double[] a = new double[d * d];
        double[] b = new double[d];
        for (int i = 0; i < d; i++) {
            b[i] = pr[i] - vr[i];
            int aOff = i * d;
            for (int j = 0; j < d; j++) {
                a[aOff + j] = vr[(j + 1) * d + i] - vr[i];
            }
        }
        Вектор x = РазложениеQR.leastSquares(new Матрица(d, d, a, true), new Вектор(b, true));
        double[] xr = x.raw();
        double[] y = new double[d + 1];
        y[0] = 1.0;
        for (int i = 0; i < d; i++) {
            y[i + 1] = xr[i];
            y[0] -= xr[i];
        }
        return new Вектор(y, true);
    }

    @иркут.рантайм.IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор barycentric(Матрица vertices, Вектор point) { return барицентрические(vertices, point); }
}
