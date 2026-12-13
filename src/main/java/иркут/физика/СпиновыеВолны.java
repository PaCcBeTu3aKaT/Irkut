package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class СпиновыеВолны {
    private СпиновыеВолны() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double дисперсия(double k, double spacing, double exchange, double spin, double gap) {
        finite(k,spacing,exchange,spin,gap);require(spacing>0&&exchange>=0&&spin>=0&&gap>=0);double s=Math.sin(result(k*spacing)*.5);return result(gap+4*exchange*spin*s*s);
    }
    public static double dispersion(double k, double spacing, double exchange, double spin, double gap) { return дисперсия(k, spacing, exchange, spin, gap); }
    public static double групповая_скорость(double k, double spacing, double exchange, double spin) {
        finite(k,spacing,exchange,spin);require(spacing>0&&exchange>=0&&spin>=0);return result(2*exchange*spin*spacing*Math.sin(result(k*spacing)));
    }
    public static double groupVelocity(double k, double spacing, double exchange, double spin) { return групповая_скорость(k, spacing, exchange, spin); }

}
