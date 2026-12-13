package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class ПолитропныйГаз {
    private ПолитропныйГаз() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор state(double density, double k, double gamma) { if(!(density>0&&k>0&&gamma>1&&gamma<=2&&Double.isFinite(density+k+gamma)))throw new IllegalArgumentException();double p=k*Math.pow(density,gamma),e=density+p/(gamma-1);return new Вектор(new double[]{p,e,gamma*p/(e+p)}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор состояние(double density, double k, double gamma) { return state(density, k, gamma); }
}
