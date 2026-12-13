package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class АдиабатическоеОхлаждение {
    private АдиабатическоеОхлаждение() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double температура(double initial, double initialVolume, double volume, double gamma) {
        finite(initial,initialVolume,volume,gamma);require(initial>0&&initialVolume>0&&volume>0&&gamma>1);return result(Math.exp(Math.log(initial)+(gamma-1)*(Math.log(initialVolume)-Math.log(volume))));
    }
    public static double temperature(double initial, double initialVolume, double volume, double gamma) { return температура(initial, initialVolume, volume, gamma); }
    public static double давление(double initial, double initialVolume, double volume, double gamma) {
        finite(initial,initialVolume,volume,gamma);require(initial>0&&initialVolume>0&&volume>0&&gamma>1);return result(Math.exp(Math.log(initial)+gamma*(Math.log(initialVolume)-Math.log(volume))));
    }
    public static double pressure(double initial, double initialVolume, double volume, double gamma) { return давление(initial, initialVolume, volume, gamma); }

}
