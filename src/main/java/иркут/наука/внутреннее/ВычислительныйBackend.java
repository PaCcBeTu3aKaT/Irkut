package иркут.наука.внутреннее;

public interface ВычислительныйBackend {
    static void require(boolean ok) {
        if (!ok) {
            throw new IllegalArgumentException("Параметры");
        }
    }

    static void finite(double... a) {
        for (double v : a) {
            require(Double.isFinite(v));
        }
    }

    String name();

    double dot(double[] a, double[] b);

    double[] multiply(int rows, int inner, int cols, double[] a, double[] b);

    double[] periodicLaplacian(double[] a, int[] shape, double[] spacing);

    default boolean isSimdAvailable() {
        return false;
    }

    default double dotSimd(double[] a, double[] b) {
        return dot(a, b);
    }

    default double normSq(double[] a) {
        return dotSimd(a, a);
    }

    default void axpyInto(double alpha, double[] x, double[] y) {
        require(x.length == y.length && Double.isFinite(alpha));
        for (int i = 0; i < y.length; i++) {
            y[i] += alpha * x[i];
        }
    }

    default void scaleInto(double alpha, double[] x, double[] out) {
        require(x.length == out.length && Double.isFinite(alpha));
        for (int i = 0; i < out.length; i++) {
            out[i] = alpha * x[i];
        }
    }

    default void addScaledInto(double[] a, double alpha, double[] b, double[] out) {
        require(a.length == b.length && a.length == out.length && Double.isFinite(alpha));
        for (int i = 0; i < out.length; i++) {
            out[i] = a[i] + alpha * b[i];
        }
    }

    default void multiplyInto(int rows, int inner, int cols, double[] a, double[] b, double[] out) {
        require(rows > 0 && inner > 0 && cols > 0
                && a.length == Math.multiplyExact(rows, inner)
                && b.length == Math.multiplyExact(inner, cols)
                && out.length == Math.multiplyExact(rows, cols));
        if (out == a || out == b) {
            double[] temp = new double[out.length];
            multiplyInto(rows, inner, cols, a, b, temp);
            System.arraycopy(temp,0,out,0,out.length);
            return;
        }
        java.util.Arrays.fill(out, 0.0);
        for (int i = 0; i < rows; i++) {
            int outRow = i * cols;
            int aRow = i * inner;
            for (int k = 0; k < inner; k++) {
                double aik = a[aRow + k];
                int bRow = k * cols;
                for (int j = 0; j < cols; j++) {
                    out[outRow + j] += aik * b[bRow + j];
                }
            }
        }
    }

    default void periodicLaplacianInto(double[] a, int[] shape, double[] spacing, double[] out) {
        double[] res = periodicLaplacian(a, shape, spacing);
        require(res.length == out.length);
        System.arraycopy(res, 0, out, 0, res.length);
    }
}
