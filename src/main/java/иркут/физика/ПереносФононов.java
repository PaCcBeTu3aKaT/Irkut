package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ПереносФононов {
    private ПереносФононов() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double теплопроводность(double capacity, double speed, double meanFreePath) {
        finite(capacity,speed,meanFreePath);require(capacity>=0&&speed>=0&&meanFreePath>=0);return result((capacity/3)*speed*meanFreePath);
    }
    public static double conductivity(double capacity, double speed, double meanFreePath) { return теплопроводность(capacity, speed, meanFreePath); }
    public static double эффективная_длина(Вектор paths) {
        double min=Double.POSITIVE_INFINITY;for(double x:paths.data()){finite(x);require(x>0);min=Math.min(min,x);}double s=0;for(double x:paths.data())s+=min/x;return min/s;
    }
    public static double effectivePath(Вектор paths) { return эффективная_длина(paths); }

}
