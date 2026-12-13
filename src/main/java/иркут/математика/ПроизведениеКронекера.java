package иркут.математика;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;

public final class ПроизведениеКронекера {
    private ПроизведениеКронекера() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица умножить(Матрица a, Матрица b) {
        double[] ar = a.raw();
        double[] br = b.raw();
        Ядро.finite(ar);
        Ядро.finite(br);
        int aRows = a.rows(), aCols = a.cols();
        int bRows = b.rows(), bCols = b.cols();
        int outRows = Math.multiplyExact(aRows, bRows);
        int outCols = Math.multiplyExact(aCols, bCols);
        double[] z = new double[Math.multiplyExact(outRows, outCols)];
        for (int i = 0; i < aRows; i++) {
            for (int j = 0; j < aCols; j++) {
                double aij = ar[i * aCols + j];
                for (int k = 0; k < bRows; k++) {
                    int zOff = (i * bRows + k) * outCols + j * bCols;
                    int bOff = k * bCols;
                    for (int l = 0; l < bCols; l++) {
                        z[zOff + l] = Ядро.checkedFinite(aij * br[bOff + l], "Переполнение");
                    }
                }
            }
        }
        return new Матрица(outRows, outCols, z, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Матрица product(Матрица a, Матрица b) { return умножить(a, b); }
}
