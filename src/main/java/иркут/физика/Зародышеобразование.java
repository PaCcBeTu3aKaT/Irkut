package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class Зародышеобразование {
    private Зародышеобразование() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double свободная_энергия(double radius, double tension, double driving) {
        finite(radius,tension,driving);require(radius>=0&&tension>0&&driving>0);return result(4*Math.PI*radius*radius*(tension-radius*driving/3));
    }
    public static double freeEnergy(double radius, double tension, double driving) { return свободная_энергия(radius, tension, driving); }
    public static double критический_радиус(double tension, double driving) {
        finite(tension,driving);require(tension>0&&driving>0);return result(2*(tension/driving));
    }
    public static double criticalRadius(double tension, double driving) { return критический_радиус(tension, driving); }
    public static double барьер(double tension, double driving) {
        double r=criticalRadius(tension,driving);return result(4*Math.PI/3*tension*r*r);
    }
    public static double barrier(double tension, double driving) { return барьер(tension, driving); }

}
