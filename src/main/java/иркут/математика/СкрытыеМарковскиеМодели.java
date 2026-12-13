package иркут.математика;

public final class СкрытыеМарковскиеМодели {
    private СкрытыеМарковскиеМодели() {}

    private static void checkRow(double[] a, int off, int len) {
        double s = 0;
        for (int i = 0; i < len; i++) {
            double q = a[off + i];
            if (!(q >= 0 && q <= 1)) throw new IllegalArgumentException();
            s += q;
        }
        if (Math.abs(s - 1) > 1e-12) throw new IllegalArgumentException();
    }

    public static double logLikelihood(Вектор initial, Матрица transition, Матрица emission, Вектор observations) {
        int n = initial.size();
        if (transition.rows() != n || transition.cols() != n || emission.rows() != n) {
            throw new IllegalArgumentException();
        }
        double[] init = initial.raw();
        double[] tr = transition.raw();
        double[] em = emission.raw();
        int emCols = emission.cols();
        checkRow(init, 0, n);
        for (int i = 0; i < n; i++) checkRow(tr, i * n, n);
        for (int i = 0; i < n; i++) checkRow(em, i * emCols, emCols);
        double[] obs = observations.raw();
        double[] a = init.clone();
        double[] b = new double[n];
        double log = 0;
        for (int t = 0; t < obs.length; t++) {
            double o = obs[t];
            int j = (int) o;
            if (j != o || j < 0 || j >= emCols) throw new IllegalArgumentException();
            double s = 0;
            for (int i = 0; i < n; i++) {
                double val;
                if (t == 0) {
                    val = a[i];
                } else {
                    val = 0;
                    for (int k = 0; k < n; k++) {
                        val += a[k] * tr[k * n + i];
                    }
                }
                val *= em[i * emCols + j];
                b[i] = val;
                s += val;
            }
            if (s == 0) return Double.NEGATIVE_INFINITY;
            log += Math.log(s);
            double invS = 1.0 / s;
            for (int i = 0; i < n; i++) {
                a[i] = b[i] * invS;
            }
        }
        return log;
    }

    public static double логарифм_правдоподобия(Вектор initial, Матрица transition, Матрица emission, Вектор observations) {
        return logLikelihood(initial, transition, emission, observations);
    }
}
