package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class РеконструкцияWENO {
    private РеконструкцияWENO() {}

    public static double left(Вектор stencil) { if(stencil.size()!=5)throw new IllegalArgumentException();return иркут.наука.внутреннее.ЯдроMHD.weno(stencil.data()); }
    public static double левая(Вектор stencil) { return left(stencil); }
}
