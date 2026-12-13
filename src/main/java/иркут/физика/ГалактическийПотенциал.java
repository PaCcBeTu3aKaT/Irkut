package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ГалактическийПотенциал {
    private ГалактическийПотенциал() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double потенциал(double gm, double radius, double scale) {
        finite(gm,radius,scale);require(gm>=0&&radius>=0&&scale>0);return result(-gm/Math.hypot(radius,scale));
    }
    public static double potential(double gm, double radius, double scale) { return потенциал(gm, radius, scale); }
    public static double доля_массы(double radius, double scale) {
        finite(radius,scale);require(radius>=0&&scale>0);double q=radius/Math.hypot(radius,scale);return q*q*q;
    }
    public static double massFraction(double radius, double scale) { return доля_массы(radius, scale); }
    public static double круговая_скорость(double gm, double radius, double scale) {
        finite(gm,radius,scale);require(gm>=0&&radius>=0&&scale>0);double h=Math.hypot(radius,scale);return result(Math.sqrt(gm/h)*(radius/h));
    }
    public static double circularSpeed(double gm, double radius, double scale) { return круговая_скорость(gm, radius, scale); }

}
