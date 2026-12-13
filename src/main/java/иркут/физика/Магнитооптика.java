package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class Магнитооптика {
    private Магнитооптика() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double угол(double verdet, double field, double length) {
        finite(verdet,field,length);require(length>=0);return result(verdet*field*length);
    }
    public static double angle(double verdet, double field, double length) { return угол(verdet, field, length); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица вращение(double angle) {
        finite(angle);double c=Math.cos(angle),s=Math.sin(angle);return Матрица.mat2(c,-s,s,c);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица rotation(double angle) { return вращение(angle); }

}
