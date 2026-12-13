package иркут.математика;
import иркут.рантайм.IrkutMetadata;

public final class Ортогонализация {
    private Ортогонализация() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица basis(Матрица a, double tolerance) {
        if (!(tolerance > 0 && Double.isFinite(tolerance)) || a.rows() < a.cols()) {
            throw new IllegalArgumentException();
        }
        int n = a.rows();
        int k = a.cols();
        double[] ar = a.raw();
        double[] q = new double[n * k];
        double[] x = new double[n];
        for (int j = 0; j < k; j++) {
            for (int i = 0; i < n; i++) {
                x[i] = ar[i * k + j];
            }
            for (int pass = 0; pass < 2; pass++) {
                for (int l = 0; l < j; l++) {
                    double d = 0;
                    for (int i = 0; i < n; i++) {
                        d += q[i * k + l] * x[i];
                    }
                    for (int i = 0; i < n; i++) {
                        x[i] -= d * q[i * k + l];
                    }
                }
            }
            double z = 0;
            for (double v : x) {
                z = Math.hypot(z, v);
            }
            if (!(z > tolerance && Double.isFinite(z))) {
                throw new ArithmeticException("Rank");
            }
            for (int i = 0; i < n; i++) {
                q[i * k + j] = x[i] / z;
            }
        }
        return new Матрица(n, k, q, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица базис(Матрица a, double tolerance) { return basis(a, tolerance); }
}
