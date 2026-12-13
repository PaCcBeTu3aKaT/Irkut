package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ДвойнойЭлектрическийСлой {
    private ДвойнойЭлектрическийСлой() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double потенциал(double surface, double distance, double debye) {
        finite(surface,distance,debye);require(distance>=0&&debye>0);if(distance==0)return surface;double x=Math.tanh(surface/4)*Math.exp(-distance/debye);if(Math.abs(x)>=1)throw new ArithmeticException("Точность потенциала");return result(2*(Math.log1p(x)-Math.log1p(-x)));
    }
    public static double potential(double surface, double distance, double debye) { return потенциал(surface, distance, debye); }
    public static double заряд(double surface, double permittivity, double debye, double thermalVoltage) {
        finite(surface,permittivity,debye,thermalVoltage);require(permittivity>0&&debye>0&&thermalVoltage>0);return result(2*permittivity/debye*thermalVoltage*Math.sinh(surface/2));
    }
    public static double charge(double surface, double permittivity, double debye, double thermalVoltage) { return заряд(surface, permittivity, debye, thermalVoltage); }

}
