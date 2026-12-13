package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ФотоннаяСтатистика {
    private ФотоннаяСтатистика() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double когерентное(int n, double mean) {
        finite(mean);require(n>=0&&mean>=0);if(mean==0)return n==0?1:0;double log=-mean;if(n<32){for(int i=1;i<=n;i++)log+=Math.log(mean)-Math.log(i);}else{double z=1.0/n,d=(mean-n)/n,logRatio=Math.log(mean)-Math.log(n);double dev=Math.abs(d)<.5?n*(Math.log1p(d)-d):n*logRatio+(n-mean);log=dev-.5*Math.log(2*Math.PI*n)-z*(1.0/12-z*z*(1.0/360-z*z/1260));}return result(Math.exp(log));
    }
    public static double coherent(int n, double mean) { return когерентное(n, mean); }
    public static double тепловое(int n, double mean) {
        finite(mean);require(n>=0&&mean>=0);if(mean==0)return n==0?1:0;return result(Math.exp(-Math.log1p(mean)-(n==0?0:n*(mean<1?Math.log1p(mean)-Math.log(mean):Math.log1p(1/mean)))));
    }
    public static double thermal(int n, double mean) { return тепловое(n, mean); }

}
