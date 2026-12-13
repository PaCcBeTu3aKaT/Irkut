package иркут.математика;
import иркут.рантайм.IrkutMetadata;

public final class СпектральнаяПлотность {
    private СпектральнаяПлотность() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица periodogram(Вектор signal, double samplingRate) {
        if (!(samplingRate > 0 && Double.isFinite(samplingRate))) {
            throw new IllegalArgumentException();
        }
        double[] s = signal.raw();
        int n = s.length;
        for (double x : s) {
            if (!Double.isFinite(x)) {
                throw new IllegalArgumentException();
            }
        }
        int k = n / 2 + 1;
        double[] a = new double[k * 2];
        for (int i = 0; i < k; i++) {
            double re = 0;
            double im = 0;
            double factor = 2 * Math.PI * i / n;
            for (int j = 0; j < n; j++) {
                double x = s[j];
                double t = factor * j;
                re += x * Math.cos(t);
                im -= x * Math.sin(t);
            }
            a[2 * i] = samplingRate * i / n;
            a[2 * i + 1] = (re * re + im * im) / n / samplingRate * ((i == 0 || n % 2 == 0 && i == n / 2) ? 1.0 : 2.0);
        }
        return new Матрица(k, 2, a, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица периодограмма(Вектор signal, double samplingRate) { return periodogram(signal, samplingRate); }
}
