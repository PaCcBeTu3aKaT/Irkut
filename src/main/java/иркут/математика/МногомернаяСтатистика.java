package иркут.математика;
import иркут.рантайм.IrkutMetadata;

public final class МногомернаяСтатистика {
    private МногомернаяСтатистика() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица ковариация(Матрица observations) {
        int n = observations.rows();
        int d = observations.cols();
        if (n < 2) {
            throw new IllegalArgumentException();
        }
        double[] obs = observations.raw();
        double[] mean = new double[d];
        double[] m2 = new double[d * d];
        double[] delta = new double[d];
        for (int i = 0; i < n; i++) {
            int rowOff = i * d;
            for (int j = 0; j < d; j++) {
                double v = obs[rowOff + j];
                if (!Double.isFinite(v)) {
                    throw new IllegalArgumentException();
                }
                double del = v - mean[j];
                delta[j] = del;
                mean[j] += del / (i + 1);
            }
            for (int j = 0; j < d; j++) {
                double dj = delta[j];
                int mOff = j * d;
                for (int k = 0; k <= j; k++) {
                    m2[mOff + k] += dj * (obs[rowOff + k] - mean[k]);
                }
            }
        }
        for (int j = 0; j < d; j++) {
            for (int k = 0; k <= j; k++) {
                double val = m2[j * d + k] / (n - 1);
                m2[j * d + k] = val;
                m2[k * d + j] = val;
            }
        }
        return new Матрица(d, d, m2, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица covariance(Матрица observations) { return ковариация(observations); }

    public static double махаланобис(Вектор x, Вектор mean, Матрица cov) {
        Вектор d = x.sub(mean);
        return Math.sqrt(Math.max(0, d.dot(РазложениеХолецкого.solve(cov, d))));
    }

    public static double mahalanobis(Вектор x, Вектор mean, Матрица cov) { return махаланобис(x, mean, cov); }
}
