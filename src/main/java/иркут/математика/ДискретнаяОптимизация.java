package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import java.util.Arrays;

public final class ДискретнаяОптимизация {
    private ДискретнаяОптимизация() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор назначения(Матрица cost) {
        int n = cost.rows(), m = cost.cols();
        if (n > m) throw new IllegalArgumentException("Строк больше, чем столбцов");
        double[] raw = cost.raw();
        double scale = 0;
        for (double x : raw) {
            if (!Double.isFinite(x)) throw new IllegalArgumentException("Неконечная стоимость");
            scale = Math.max(scale, Math.abs(x));
        }
        if (scale == 0) scale = 1;
        double invScale = 1.0 / scale;
        double[] u = new double[n + 1], v = new double[m + 1], min = new double[m + 1];
        int[] p = new int[m + 1], way = new int[m + 1];
        boolean[] used = new boolean[m + 1];
        for (int i = 1; i <= n; i++) {
            p[0] = i;
            int j0 = 0;
            Arrays.fill(min, Double.POSITIVE_INFINITY);
            Arrays.fill(used, false);
            do {
                used[j0] = true;
                int i0 = p[j0], j1 = 0;
                int rowOff = (i0 - 1) * m;
                double delta = Double.POSITIVE_INFINITY;
                double ui0 = u[i0];
                for (int j = 1; j <= m; j++) {
                    if (!used[j]) {
                        double cur = raw[rowOff + j - 1] * invScale - ui0 - v[j];
                        if (cur < min[j]) {
                            min[j] = cur;
                            way[j] = j0;
                        }
                        if (min[j] < delta) {
                            delta = min[j];
                            j1 = j;
                        }
                    }
                }
                if (!Double.isFinite(delta)) throw new ArithmeticException("Не удалось построить назначение");
                for (int j = 0; j <= m; j++) {
                    if (used[j]) {
                        u[p[j]] += delta;
                        v[j] -= delta;
                    } else {
                        min[j] -= delta;
                    }
                }
                j0 = j1;
            } while (p[j0] != 0);
            do {
                int j1 = way[j0];
                p[j0] = p[j1];
                j0 = j1;
            } while (j0 != 0);
        }
        double[] out = new double[n];
        for (int j = 1; j <= m; j++) {
            if (p[j] != 0) out[p[j] - 1] = j - 1;
        }
        return new Вектор(out, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор assignment(Матрица cost) { return назначения(cost); }

    public static double стоимость_назначения(Матрица cost, Вектор assignment) {
        if (assignment.size() != cost.rows()) throw new IllegalArgumentException("Размер назначения");
        int cols = cost.cols();
        double[] ar = cost.raw();
        double[] asg = assignment.raw();
        boolean[] used = new boolean[cols];
        double sum = 0;
        for (int i = 0; i < cost.rows(); i++) {
            double x = asg[i];
            if (x < 0 || x >= cols || x != Math.rint(x)) throw new IllegalArgumentException("Индекс столбца");
            int j = (int) x;
            if (used[j]) throw new IllegalArgumentException("Повтор столбца");
            used[j] = true;
            sum += ar[i * cols + j];
        }
        if (!Double.isFinite(sum)) throw new ArithmeticException("Неконечная стоимость");
        return sum;
    }

    public static double assignmentCost(Матрица cost, Вектор assignment) { return стоимость_назначения(cost, assignment); }
}
