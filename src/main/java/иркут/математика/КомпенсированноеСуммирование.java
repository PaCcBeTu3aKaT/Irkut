package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class КомпенсированноеСуммирование {
    private КомпенсированноеСуммирование() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double сумма(Вектор x) {
        double s=0,c=0;double[] a=x.raw();finite(a);for(double v:a){double t=s+v;if(!Double.isFinite(t))return exactFallback(a);c+=Math.abs(s)>=Math.abs(v)?(s-t)+v:(v-t)+s;if(!Double.isFinite(c))return exactFallback(a);s=t;}double out=s+c;return Double.isFinite(out)?out:exactFallback(a);
    }
    private static double exactFallback(double[] a){BigDecimal s=BigDecimal.ZERO;for(double v:a){иркут.наука.внутреннее.Ядро.cancel();s=s.add(new BigDecimal(v));}return result(s.doubleValue());}
    public static double sum(Вектор x) { return сумма(x); }

}
