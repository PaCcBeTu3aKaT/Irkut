package иркут.математика;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;

public final class МатрицаТёплица {
    private МатрицаТёплица() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица построить(Вектор column, Вектор row) {
        double[] c = column.raw();
        double[] r = row.raw();
        Ядро.finite(c);
        Ядро.finite(r);
        Ядро.require(c[0] == r[0]);
        int rows = c.length;
        int cols = r.length;
        double[] a = new double[Math.multiplyExact(rows, cols)];
        for (int i = 0; i < rows; i++) {
            int off = i * cols;
            for (int j = 0; j < cols; j++) {
                a[off + j] = i >= j ? c[i - j] : r[j - i];
            }
        }
        return new Матрица(rows, cols, a, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица of(Вектор column, Вектор row) { return построить(column, row); }
}
