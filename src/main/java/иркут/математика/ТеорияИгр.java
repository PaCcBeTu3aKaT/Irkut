package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import java.util.*;

public final class ТеорияИгр {
    private ТеорияИгр() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица равновесия_нэша(Матрица a, Матрица b) {
        int rows = a.rows();
        int cols = a.cols();
        if (rows != b.rows() || cols != b.cols()) {
            throw new IllegalArgumentException("Размер");
        }
        double[] ar = a.raw();
        double[] br = b.raw();
        for (double x : ar) {
            if (!Double.isFinite(x)) throw new IllegalArgumentException("Выигрыш");
        }
        for (double x : br) {
            if (!Double.isFinite(x)) throw new IllegalArgumentException("Выигрыш");
        }
        double[] col = new double[cols];
        double[] row = new double[rows];
        Arrays.fill(col, Double.NEGATIVE_INFINITY);
        Arrays.fill(row, Double.NEGATIVE_INFINITY);
        for (int i = 0; i < rows; i++) {
            int off = i * cols;
            for (int j = 0; j < cols; j++) {
                col[j] = Math.max(col[j], ar[off + j]);
                row[i] = Math.max(row[i], br[off + j]);
            }
        }
        double[] out = new double[ar.length];
        for (int i = 0; i < rows; i++) {
            int off = i * cols;
            for (int j = 0; j < cols; j++) {
                out[off + j] = (ar[off + j] == col[j] && br[off + j] == row[i]) ? 1.0 : 0.0;
            }
        }
        return new Матрица(rows, cols, out, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица pureNash(Матрица a, Матрица b) { return равновесия_нэша(a, b); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор границы_цены(Матрица a) {
        int rows = a.rows();
        int cols = a.cols();
        double[] ar = a.raw();
        double lo = Double.NEGATIVE_INFINITY;
        double hi = Double.POSITIVE_INFINITY;
        for (int i = 0; i < rows; i++) {
            double m = Double.POSITIVE_INFINITY;
            int off = i * cols;
            for (int j = 0; j < cols; j++) {
                double v = ar[off + j];
                if (!Double.isFinite(v)) throw new IllegalArgumentException("Выигрыш");
                m = Math.min(m, v);
            }
            lo = Math.max(lo, m);
        }
        for (int j = 0; j < cols; j++) {
            double m = Double.NEGATIVE_INFINITY;
            for (int i = 0; i < rows; i++) {
                m = Math.max(m, ar[i * cols + j]);
            }
            hi = Math.min(hi, m);
        }
        return new Вектор(new double[]{lo, hi}, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Вектор saddleBounds(Матрица a) { return границы_цены(a); }
}
