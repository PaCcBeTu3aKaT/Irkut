package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ОсмотическоеДавление {
    private ОсмотическоеДавление() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double давление(double concentration, double temperature, double factor) {
        finite(concentration,temperature,factor);require(concentration>=0&&temperature>=0&&factor>=0);return result(8.31446261815324*temperature*concentration*factor);
    }
    public static double pressure(double concentration, double temperature, double factor) { return давление(concentration, temperature, factor); }
    public static double поток(double hydraulic, double pressureDifference, double osmoticDifference, double reflection) {
        finite(hydraulic,pressureDifference,osmoticDifference,reflection);require(hydraulic>=0&&reflection>=0&&reflection<=1);return result(hydraulic*(pressureDifference-reflection*osmoticDifference));
    }
    public static double flux(double hydraulic, double pressureDifference, double osmoticDifference, double reflection) { return поток(hydraulic, pressureDifference, osmoticDifference, reflection); }

}
