package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class МетрикаРейсснераНордстрёма {
    private МетрикаРейсснераНордстрёма() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double квадрат_лапса(double radius, double mass, double charge) {
        finite(radius,mass,charge);require(radius>0&&mass>=0);double q=charge/radius;return result(1-2*(mass/radius)+q*q);
    }
    public static double lapseSquared(double radius, double mass, double charge) { return квадрат_лапса(radius, mass, charge); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор горизонты(double mass, double charge) {
        finite(mass,charge);require(mass>0&&Math.abs(charge)<=mass);double q=Math.abs(charge)/mass,s=Math.sqrt((1-q)*(1+q));return new Вектор(new double[]{(charge/mass)*charge/(1+s),result(mass*(1+s))});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор horizons(double mass, double charge) { return горизонты(mass, charge); }

}
