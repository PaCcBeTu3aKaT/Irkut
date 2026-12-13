package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import java.util.*;

public final class КратчайшиеПути {
    private КратчайшиеПути() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор дейкстра(Матрица weights, int source) {
        int n = weights.rows();
        if (n != weights.cols() || source < 0 || source >= n) throw new IllegalArgumentException("Граф");
        double[] w = weights.raw();
        for (double x : w) {
            if (Double.isNaN(x) || x < 0) throw new IllegalArgumentException("Вес");
        }
        double[] d = new double[n];
        Arrays.fill(d, Double.POSITIVE_INFINITY);
        d[source] = 0;
        boolean[] used = new boolean[n];
        for (int k = 0; k < n; k++) {
            int u = -1;
            for (int i = 0; i < n; i++) {
                if (!used[i] && (u < 0 || d[i] < d[u])) u = i;
            }
            if (!Double.isFinite(d[u])) break;
            used[u] = true;
            double du = d[u];
            int uOff = u * n;
            for (int j = 0; j < n; j++) {
                d[j] = Math.min(d[j], du + w[uOff + j]);
            }
        }
        return new Вектор(d, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор dijkstra(Матрица weights, int source) { return дейкстра(weights, source); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица флойд_уоршелл(Матрица weights) {
        int n = weights.rows();
        if (n != weights.cols()) throw new IllegalArgumentException("Граф");
        double[] a = weights.data();
        for (int i = 0; i < n; i++) {
            int off = i * n;
            for (int j = 0; j < n; j++) {
                double x = a[off + j];
                if (Double.isNaN(x) || x == Double.NEGATIVE_INFINITY) throw new IllegalArgumentException("Вес");
            }
            a[off + i] = Math.min(0, a[off + i]);
        }
        for (int k = 0; k < n; k++) {
            int kOff = k * n;
            for (int i = 0; i < n; i++) {
                int iOff = i * n;
                double aik = a[iOff + k];
                for (int j = 0; j < n; j++) {
                    double q = aik + a[kOff + j];
                    if (Double.isNaN(q) || q == Double.NEGATIVE_INFINITY) throw new ArithmeticException("Переполнение");
                    a[iOff + j] = Math.min(a[iOff + j], q);
                }
            }
        }
        for (int i = 0; i < n; i++) {
            if (a[i * n + i] < 0) throw new ArithmeticException("Отрицательный цикл");
        }
        return new Матрица(n, n, a, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица floydWarshall(Матрица weights) { return флойд_уоршелл(weights); }
}
