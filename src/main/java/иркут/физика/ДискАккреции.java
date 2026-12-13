package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ДискАккреции {
    private ДискАккреции() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double поток(double gm, double massRate, double radius, double innerRadius) {
        finite(gm,massRate,radius,innerRadius);require(gm>=0&&massRate>=0&&innerRadius>0&&radius>=innerRadius);return result(3/(8*Math.PI)*(gm/radius)*(massRate/radius)/radius*(-Math.expm1(.5*Math.log(innerRadius/radius))));
    }
    public static double flux(double gm, double massRate, double radius, double innerRadius) { return поток(gm, massRate, radius, innerRadius); }
    public static double температура(double flux) {
        finite(flux);require(flux>=0);return result(Math.sqrt(Math.sqrt(flux)/Math.sqrt(5.670374419e-8)));
    }
    public static double temperature(double flux) { return температура(flux); }

}
