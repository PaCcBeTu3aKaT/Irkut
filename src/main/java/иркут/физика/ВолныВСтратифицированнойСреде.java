package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ВолныВСтратифицированнойСреде {
    private ВолныВСтратифицированнойСреде() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double частота_квадрат(double gravity, double density, double gradient) {
        finite(gravity,density,gradient);require(gravity>=0&&density>0);return result(-gravity*gradient/density);
    }
    public static double bruntVaisalaSquared(double gravity, double density, double gradient) { return частота_квадрат(gravity, density, gradient); }
    public static double частота(double buoyancyFrequency, double horizontalK, double verticalK) {
        finite(buoyancyFrequency,horizontalK,verticalK);require(buoyancyFrequency>=0&&(horizontalK!=0||verticalK!=0));return result(buoyancyFrequency*(Math.abs(horizontalK)/Math.hypot(horizontalK,verticalK)));
    }
    public static double frequency(double buoyancyFrequency, double horizontalK, double verticalK) { return частота(buoyancyFrequency, horizontalK, verticalK); }

}
