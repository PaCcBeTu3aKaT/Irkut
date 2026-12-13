package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ТеплоёмкостьЭйнштейна {
    private ТеплоёмкостьЭйнштейна() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double теплоёмкость(double ratio) {
        finite(ratio);require(ratio>=0);if(ratio<1e-8)return 1;if(ratio>750)return 0;double a=ratio*Math.exp(-ratio*.5)/(-Math.expm1(-ratio));return a*a;
    }
    public static double capacity(double ratio) { return теплоёмкость(ratio); }
    public static double заполнение(double ratio) {
        finite(ratio);require(ratio>0);return result(1/Math.expm1(ratio));
    }
    public static double occupation(double ratio) { return заполнение(ratio); }

}
