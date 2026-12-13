package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class МодельВанДерВаальса {
    private МодельВанДерВаальса() {}

    public static double pressure(double volume, double temperature, double a, double b) { Физика.положительное(temperature);Физика.положительное(a);Физика.положительное(b);if(!(volume>b&&Double.isFinite(volume)))throw new IllegalArgumentException();return Физика.R*temperature/(volume-b)-a/volume/volume; }
    public static double давление(double volume, double temperature, double a, double b) { return pressure(volume, temperature, a, b); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор critical(double a, double b) { Физика.положительное(a);Физика.положительное(b);return new Вектор(new double[]{3*b,8*a/(27*Физика.R*b),a/(27*b*b)}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор критические(double a, double b) { return critical(a, b); }
}
