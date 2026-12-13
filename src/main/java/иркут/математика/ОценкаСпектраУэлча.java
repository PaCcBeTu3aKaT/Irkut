package иркут.математика;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;

public final class ОценкаСпектраУэлча {
    private ОценкаСпектраУэлча() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица спектр(Вектор x, double sampleRate, int segment, int overlap) {
        double[] xr = x.raw();
        Ядро.require(sampleRate > 0 && Double.isFinite(sampleRate) && segment >= 2 && segment <= xr.length && overlap >= 0 && overlap < segment);
        Ядро.finite(xr);
        int n = segment / 2 + 1;
        int count = 0;
        double[] z = new double[n * 2];
        double[] w = new double[segment];
        double norm = 0;
        for (int i = 0; i < segment; i++) {
            w[i] = 0.5 - 0.5 * Math.cos(2 * Math.PI * i / segment);
            norm += w[i] * w[i];
        }
        double[] cosT = new double[n * segment];
        double[] sinT = new double[n * segment];
        for (int k = 0; k < n; k++) {
            int off = k * segment;
            for (int i = 0; i < segment; i++) {
                double t = 2 * Math.PI * k * i / segment;
                cosT[off + i] = Math.cos(t);
                sinT[off + i] = Math.sin(t);
            }
        }
        double[] segBuf = new double[segment];
        int step = segment - overlap;
        for (int start = 0; start <= xr.length - segment; start += step) {
            Ядро.cancel();
            count++;
            for (int i = 0; i < segment; i++) {
                segBuf[i] = w[i] * xr[start + i];
            }
            for (int k = 0; k < n; k++) {
                int off = k * segment;
                double a = 0;
                double b = 0;
                for (int i = 0; i < segment; i++) {
                    double q = segBuf[i];
                    a += q * cosT[off + i];
                    b -= q * sinT[off + i];
                }
                double scale = (k == 0 || (segment % 2 == 0 && k == segment / 2)) ? 1.0 : 2.0;
                z[2 * k + 1] += scale * (a * a + b * b) / (sampleRate * norm);
            }
        }
        for (int k = 0; k < n; k++) {
            z[2 * k] = k * sampleRate / segment;
            z[2 * k + 1] /= count;
        }
        return new Матрица(n, 2, z, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица welch(Вектор x, double sampleRate, int segment, int overlap) { return спектр(x, sampleRate, segment, overlap); }
}
