package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class КалибровочноеПолеU1 {
    private КалибровочноеПолеU1() {}

    public static double action(Матрица links, Вектор sizes, double beta) { int[] sh=Сетка.shape(sizes.data(),links.rows(),1);if(links.cols()!=sh.length)throw new IllegalArgumentException();return ЯдроКТП.u1Flat(links.data(),sh,beta,null); }
    public static double действие(Матрица links, Вектор sizes, double beta) { return action(links, sizes, beta); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица gradient(Матрица links, Вектор sizes, double beta) { int[] sh=Сетка.shape(sizes.data(),links.rows(),1);if(links.cols()!=sh.length)throw new IllegalArgumentException();double[] g=new double[Math.multiplyExact(links.rows(),links.cols())];ЯдроКТП.u1Flat(links.data(),sh,beta,g);return new Матрица(links.rows(),links.cols(),g); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица градиент(Матрица links, Вектор sizes, double beta) { return gradient(links, sizes, beta); }
}
