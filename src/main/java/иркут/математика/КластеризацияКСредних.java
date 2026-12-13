package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import java.util.Arrays;

public final class КластеризацияКСредних {
    private КластеризацияКСредних() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица fit(Матрица data, Матрица centers, int iterations) {
        int n = data.rows(), d = data.cols(), k = centers.rows();
        if (centers.cols() != d || iterations < 1) throw new IllegalArgumentException();
        double[] dr = data.raw();
        double[] a = centers.data();
        double[] sums = new double[k * d];
        int[] counts = new int[k];
        for (int it = 0; it < iterations; it++) {
            Arrays.fill(sums, 0.0);
            Arrays.fill(counts, 0);
            for (int i = 0; i < n; i++) {
                int iOff = i * d;
                int best = 0;
                double min = Double.POSITIVE_INFINITY;
                for (int j = 0; j < k; j++) {
                    int jOff = j * d;
                    double dist = 0;
                    for (int l = 0; l < d; l++) {
                        dist = Math.hypot(dist, dr[iOff + l] - a[jOff + l]);
                    }
                    if (dist < min) {
                        min = dist;
                        best = j;
                    }
                }
                if (!Double.isFinite(min)) throw new ArithmeticException();
                counts[best]++;
                int bOff = best * d;
                for (int l = 0; l < d; l++) {
                    sums[bOff + l] += dr[iOff + l];
                }
            }
            for (int j = 0; j < k; j++) {
                if (counts[j] > 0) {
                    int jOff = j * d;
                    double invC = 1.0 / counts[j];
                    for (int l = 0; l < d; l++) {
                        a[jOff + l] = sums[jOff + l] * invC;
                    }
                }
            }
        }
        return new Матрица(k, d, a, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица обучить(Матрица data, Матрица centers, int iterations) { return fit(data, centers, iterations); }
}
