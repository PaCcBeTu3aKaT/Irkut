package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ДисперсияЛэнгмюра {
    private ДисперсияЛэнгмюра() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double плазменная_частота(double density) {
        finite(density);require(density>=0);return result(Math.sqrt(density)*(1.602176634e-19/Math.sqrt(8.8541878128e-12*9.1093837139e-31)));
    }
    public static double plasmaFrequency(double density) { return плазменная_частота(density); }
    public static double частота(double density, double temperature, double k) {
        finite(temperature,k);require(temperature>=0);return result(Math.hypot(plasmaFrequency(density),Math.sqrt(3*1.380649e-23/9.1093837139e-31)*Math.sqrt(temperature)*k));
    }
    public static double frequency(double density, double temperature, double k) { return частота(density, temperature, k); }

}
