package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class ПространственнаяМетрика {
    private ПространственнаяМетрика() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица inverse(Матрица g) { if(g.rows()!=3||g.cols()!=3)throw new IllegalArgumentException();return new Матрица(3,3,ЯдроОТО.inverseFlat(g.data())); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица обратная(Матрица g) { return inverse(g); }
    public static double volume(Матрица g) { if(g.rows()!=3||g.cols()!=3)throw new IllegalArgumentException();double[] a=g.data();ЯдроОТО.inverseFlat(a);return Math.sqrt(ЯдроОТО.detFlat(a)); }
    public static double объём(Матрица g) { return volume(g); }
}
