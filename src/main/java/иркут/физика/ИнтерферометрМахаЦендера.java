package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ИнтерферометрМахаЦендера {
    private ИнтерферометрМахаЦендера() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор интенсивности(double phase, double arm1, double arm2) {
        finite(phase,arm1,arm2);require(arm1>=0&&arm1<=1&&arm2>=0&&arm2<=1);double a=Math.sqrt(arm1),b=Math.sqrt(arm2),c=Math.cos(phase/2),s=Math.sin(phase/2);double p=(a+b)*.5,q=(a-b)*.5;return new Вектор(new double[]{p*p*c*c+q*q*s*s,p*p*s*s+q*q*c*c});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор intensities(double phase, double arm1, double arm2) { return интенсивности(phase, arm1, arm2); }

}
