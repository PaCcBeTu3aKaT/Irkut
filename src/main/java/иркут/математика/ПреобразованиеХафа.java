package иркут.математика;
import иркут.рантайм.IrkutMetadata;

public final class ПреобразованиеХафа {
    private ПреобразованиеХафа() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица lines(Матрица points, int angles, int bins, double radius) {
        if (points.cols() != 2 || angles < 1 || bins < 2 || !(radius > 0 && Double.isFinite(radius))) {
            throw new IllegalArgumentException();
        }
        double[] pr = points.raw();
        int n = points.rows();
        double[] a = new double[angles * bins];
        for (int i = 0; i < angles; i++) {
            double t = Math.PI * i / angles, co = Math.cos(t), si = Math.sin(t);
            int rowOff = i * bins;
            for (int j = 0; j < n; j++) {
                double q = co * pr[2 * j] + si * pr[2 * j + 1];
                if (!Double.isFinite(q)) throw new IllegalArgumentException();
                if (Math.abs(q) <= radius) {
                    int k = (int) Math.round((q / radius + 1) * (bins - 1) / 2);
                    a[rowOff + k]++;
                }
            }
        }
        return new Матрица(angles, bins, a, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица прямые(Матрица points, int angles, int bins, double radius) { return lines(points, angles, bins, radius); }
}
