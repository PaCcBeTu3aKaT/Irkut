package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.наука.внутреннее.*;
import java.util.function.*;

public final class КвадратураКленшоуКёртиса {
    private КвадратураКленшоуКёртиса() {}
    private static void require(boolean ok) { Ядро.require(ok); }
    private static void finite(double... a) { Ядро.finite(a); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица узлы_веса(int order) {
        require(order >= 1);
        double[] out = new double[(order + 1) * 2];
        for (int j = 0; j <= order; j++) {
            double theta = Math.PI * j / order;
            double w = 1;
            for (int k = 1; k <= order / 2; k++) {
                w -= ((2 * k == order) ? 1.0 : 2.0) * Math.cos(2 * k * theta) / (4.0 * k * k - 1.0);
            }
            out[2 * j] = Math.cos(theta);
            out[2 * j + 1] = 2.0 * w / order * ((j == 0 || j == order) ? 0.5 : 1.0);
        }
        return new Матрица(order + 1, 2, out, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица nodesWeights(int order) { return узлы_веса(order); }

    public static double интеграл(DoubleUnaryOperator f, double a, double b, int order) {
        finite(a, b);
        Матрица m = nodesWeights(order);
        double[] mr = m.raw();
        double mid = 0.5 * a + 0.5 * b;
        double half = 0.5 * b - 0.5 * a;
        double sum = 0;
        for (int i = 0; i < m.rows(); i++) {
            sum += mr[2 * i + 1] * f.applyAsDouble(mid + half * mr[2 * i]);
        }
        finite(sum);
        return half * sum;
    }

    public static double integrate(DoubleUnaryOperator f, double a, double b, int order) { return интеграл(f, a, b, order); }
}
