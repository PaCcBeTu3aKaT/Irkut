package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ВолныРоссби {
    private ВолныРоссби() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double частота(double kx, double ky, double beta, double inverseRadius) {
        finite(kx,ky,beta,inverseRadius);require(inverseRadius>=0);double d=kx*kx+ky*ky+inverseRadius*inverseRadius;require(d>0);return result(-beta*kx/d);
    }
    public static double frequency(double kx, double ky, double beta, double inverseRadius) { return частота(kx, ky, beta, inverseRadius); }
    public static double групповая_x(double kx, double ky, double beta, double inverseRadius) {
        finite(kx,ky,beta,inverseRadius);require(inverseRadius>=0);double d=kx*kx+ky*ky+inverseRadius*inverseRadius;require(d>0);return result(-beta/d*(1-2*kx*kx/d));
    }
    public static double groupX(double kx, double ky, double beta, double inverseRadius) { return групповая_x(kx, ky, beta, inverseRadius); }

}
