package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class ОрбитыШварцшильда {
    private ОрбитыШварцшильда() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор circular(double mass, double radius) { if(!(mass>0&&radius>3*mass&&Double.isFinite(radius)))throw new IllegalArgumentException();double q=mass/radius,d=Math.sqrt(1-3*q);return new Вектор(new double[]{(1-2*q)/d,Math.sqrt(mass*radius)/d,Math.sqrt(q)/radius}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор круговая(double mass, double radius) { return circular(mass, radius); }
    public static double isco(double mass) { return 6*Физика.положительное(mass); }
    public static double устойчивая_граница(double mass) { return isco(mass); }
}
