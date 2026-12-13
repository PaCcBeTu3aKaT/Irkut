package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ПотенциалМорзе {
    private ПотенциалМорзе() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double энергия(double distance, double equilibrium, double depth, double alpha) {
        finite(distance,equilibrium,depth,alpha);require(distance>=0&&equilibrium>0&&depth>0&&alpha>0);double q=Math.expm1(-alpha*(distance-equilibrium));return result(depth*q*q);
    }
    public static double energy(double distance, double equilibrium, double depth, double alpha) { return энергия(distance, equilibrium, depth, alpha); }
    public static double сила(double distance, double equilibrium, double depth, double alpha) {
        finite(distance,equilibrium,depth,alpha);require(distance>=0&&equilibrium>0&&depth>0&&alpha>0);double q=-alpha*(distance-equilibrium);return result(2*depth*alpha*Math.exp(q)*Math.expm1(q));
    }
    public static double force(double distance, double equilibrium, double depth, double alpha) { return сила(distance, equilibrium, depth, alpha); }

}
