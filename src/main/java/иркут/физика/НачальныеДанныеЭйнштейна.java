package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class НачальныеДанныеЭйнштейна {
    private НачальныеДанныеЭйнштейна() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор conformalPoisson(Вектор source, Вектор sizes, Вектор spacing, double tol, int sweeps) { int[] sh=Сетка.shape(sizes.data(),source.size(),3);if(sh.length!=3||spacing.size()!=3)throw new IllegalArgumentException();return new Вектор(ЯдроОТО.conformal(source.data(),sh,spacing.data(),tol,sweeps)); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор конформный_пуассон(Вектор source, Вектор sizes, Вектор spacing, double tol, int sweeps) { return conformalPoisson(source, sizes, spacing, tol, sweeps); }
}
