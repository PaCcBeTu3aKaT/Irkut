package иркут.математика;
import java.util.*;

public final class ПотокиГрафов {
    private ПотокиГрафов() {}

    public static double максимальный_поток(Матрица capacities, int source, int sink) {
        int n = capacities.rows();
        if (n != capacities.cols() || source == sink) throw new IllegalArgumentException("Граф");
        Objects.checkIndex(source, n);
        Objects.checkIndex(sink, n);
        double[] r = capacities.data();
        for (double x : r) {
            if (!(x >= 0 && Double.isFinite(x))) throw new IllegalArgumentException("Пропускная способность");
        }
        double total = 0;
        int[] p = new int[n], q = new int[n];
        while (true) {
            if (Thread.currentThread().isInterrupted()) throw new java.util.concurrent.CancellationException();
            Arrays.fill(p, -1);
            p[source] = source;
            int a = 0, b = 1;
            q[0] = source;
            while (a < b && p[sink] < 0) {
                int i = q[a++];
                int iOff = i * n;
                for (int j = 0; j < n; j++) {
                    if (p[j] < 0 && r[iOff + j] > 0) {
                        p[j] = i;
                        q[b++] = j;
                    }
                }
            }
            if (p[sink] < 0) return total;
            double d = Double.POSITIVE_INFINITY;
            for (int i = sink; i != source; i = p[i]) {
                d = Math.min(d, r[p[i] * n + i]);
            }
            for (int i = sink; i != source; i = p[i]) {
                int pi = p[i];
                r[pi * n + i] -= d;
                int rev = i * n + pi;
                r[rev] += d;
                if (!Double.isFinite(r[rev])) throw new ArithmeticException("Переполнение");
            }
            total += d;
            if (!Double.isFinite(total)) throw new ArithmeticException("Переполнение");
        }
    }

    public static double maxFlow(Матрица capacities, int source, int sink) { return максимальный_поток(capacities, source, sink); }
}
