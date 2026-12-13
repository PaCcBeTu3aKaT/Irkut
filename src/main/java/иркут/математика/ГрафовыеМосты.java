package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import java.util.*;

public final class ГрафовыеМосты {
    private ГрафовыеМосты() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица bridges(Матрица a) {
        int n = a.rows();
        if (a.cols() != n) throw new IllegalArgumentException();
        double[] ar = a.raw();
        for (int i = 0; i < n; i++) {
            int iOff = i * n;
            for (int j = 0; j < n; j++) {
                double v = ar[iOff + j];
                if ((v != 0 && v != 1) || v != ar[j * n + i] || (i == j && v != 0)) {
                    throw new IllegalArgumentException();
                }
            }
        }
        int[] time = new int[n], low = new int[n], parent = new int[n], next = new int[n], stack = new int[n];
        Arrays.fill(parent, -1);
        double[] out = new double[n * n];
        int clock = 0;
        for (int root = 0; root < n; root++) {
            if (time[root] == 0) {
                int top = 0;
                stack[0] = root;
                time[root] = low[root] = ++clock;
                while (top >= 0) {
                    int i = stack[top];
                    if (next[i] == n) {
                        top--;
                        int p = parent[i];
                        if (p >= 0) {
                            low[p] = Math.min(low[p], low[i]);
                            if (low[i] > time[p]) {
                                out[p * n + i] = 1.0;
                                out[i * n + p] = 1.0;
                            }
                        }
                        continue;
                    }
                    int j = next[i]++;
                    if (ar[i * n + j] == 0 || j == parent[i]) continue;
                    if (time[j] == 0) {
                        parent[j] = i;
                        time[j] = low[j] = ++clock;
                        stack[++top] = j;
                    } else {
                        low[i] = Math.min(low[i], time[j]);
                    }
                }
            }
        }
        return new Матрица(n, n, out, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица мосты(Матрица a) { return bridges(a); }
}
