package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class РадиационныйБаланс {
    private РадиационныйБаланс() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double чистый_поток(double temperature, double ambient, double emissivity) {
        finite(temperature,ambient,emissivity);require(temperature>=0&&ambient>=0&&emissivity>=0&&emissivity<=1);if(emissivity==0||temperature==ambient)return 0;return result(emissivity*5.670374419e-8*(temperature-ambient)*(temperature+ambient)*(temperature*temperature+ambient*ambient));
    }
    public static double netFlux(double temperature, double ambient, double emissivity) { return чистый_поток(temperature, ambient, emissivity); }
    public static double равновесие(double absorbed, double ambient, double emissivity) {
        finite(absorbed,ambient,emissivity);require(absorbed>=0&&ambient>=0&&emissivity>0&&emissivity<=1);return result(Math.sqrt(Math.hypot(ambient*ambient,Math.sqrt(absorbed/emissivity/5.670374419e-8))));
    }
    public static double equilibrium(double absorbed, double ambient, double emissivity) { return равновесие(absorbed, ambient, emissivity); }

}
