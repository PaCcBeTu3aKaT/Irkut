package иркут.математика;
import java.util.*;

public final class СтатистикаВыживания {
    private СтатистикаВыживания() {}

    @иркут.рантайм.IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица каплан_мейер(Вектор times, Вектор observed) {
        int n = times.size();
        if (observed.size() != n) throw new IllegalArgumentException();
        double[] tr = times.raw(), or = observed.raw();
        TreeMap<Double, int[]> map = new TreeMap<>();
        for (int i = 0; i < n; i++) {
            double t = tr[i], o = or[i];
            if (!(t >= 0 && Double.isFinite(t) && (o == 0 || o == 1))) throw new IllegalArgumentException();
            int[] e = map.computeIfAbsent(t, k -> new int[2]);
            e[0]++;
            e[1] += (int) o;
        }
        double[] out = new double[map.size() * 4];
        double s = 1;
        int risk = n, idx = 0;
        for (var e : map.entrySet()) {
            int d = e.getValue()[1];
            s *= 1.0 - (double) d / risk;
            out[idx++] = e.getKey();
            out[idx++] = risk;
            out[idx++] = d;
            out[idx++] = s;
            risk -= e.getValue()[0];
        }
        return new Матрица(map.size(), 4, out, true);
    }

    @иркут.рантайм.IrkutMetadata(compilerVersion = иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица kaplanMeier(Вектор times, Вектор observed) { return каплан_мейер(times, observed); }
}
