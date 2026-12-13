package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.math.*;

public final class ВыпуклаяОболочка {
    private ВыпуклаяОболочка() {}

    private static int turn(double ax, double ay, double bx, double by, double cx, double cy) {
        BigDecimal x = new BigDecimal(bx).subtract(new BigDecimal(ax));
        BigDecimal y = new BigDecimal(by).subtract(new BigDecimal(ay));
        BigDecimal u = new BigDecimal(cx).subtract(new BigDecimal(ax));
        BigDecimal v = new BigDecimal(cy).subtract(new BigDecimal(ay));
        return x.multiply(v).subtract(y.multiply(u)).signum();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица оболочка(Матрица points) {
        if (points.cols() != 2) throw new IllegalArgumentException("Две координаты");
        int n = points.rows();
        double[] src = points.raw();
        Integer[] order = new Integer[n];
        double[] xs = new double[n];
        double[] ys = new double[n];
        for (int i = 0; i < n; i++) {
            double x = src[2 * i], y = src[2 * i + 1];
            if (!Double.isFinite(x) || !Double.isFinite(y)) throw new IllegalArgumentException("Координата");
            xs[i] = x == 0 ? 0.0 : x;
            ys[i] = y == 0 ? 0.0 : y;
            order[i] = i;
        }
        Arrays.sort(order, (i, j) -> {
            int c = Double.compare(xs[i], xs[j]);
            return c != 0 ? c : Double.compare(ys[i], ys[j]);
        });
        double[] ux = new double[n];
        double[] uy = new double[n];
        int uLen = 0;
        for (int idx : order) {
            double x = xs[idx], y = ys[idx];
            if (uLen == 0 || ux[uLen - 1] != x || uy[uLen - 1] != y) {
                ux[uLen] = x;
                uy[uLen] = y;
                uLen++;
            }
        }
        if (uLen == 1) {
            return new Матрица(1, 2, new double[]{ux[0], uy[0]}, true);
        }
        double[] hx = new double[2 * uLen + 2];
        double[] hy = new double[2 * uLen + 2];
        int hLen = 0;
        for (int pass = 0; pass < 2; pass++) {
            int start = hLen;
            for (int i = 0; i < uLen; i++) {
                int idx = pass == 0 ? i : uLen - 1 - i;
                double px = ux[idx], py = uy[idx];
                while (hLen >= start + 2 && turn(hx[hLen - 2], hy[hLen - 2], hx[hLen - 1], hy[hLen - 1], px, py) <= 0) {
                    hLen--;
                }
                hx[hLen] = px;
                hy[hLen] = py;
                hLen++;
            }
            hLen--;
        }
        double[] out = new double[hLen * 2];
        for (int i = 0; i < hLen; i++) {
            out[2 * i] = hx[i];
            out[2 * i + 1] = hy[i];
        }
        return new Матрица(hLen, 2, out, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица hull(Матрица points) { return оболочка(points); }
}
