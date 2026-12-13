package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class КвантовыйОсциллятор {
    private КвантовыйОсциллятор() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double волновая_функция(int n, double x) {
        finite(x);require(n>=0&&n<=1000000);double log=-.5*x*x-.25*Math.log(Math.PI);if(n==0||!Double.isFinite(log))return Math.exp(log);if(Math.abs(x)>Math.sqrt(2.0*n+1)+80)return 0;double a=1,b=Math.sqrt(2)*x;int scale=0;for(int k=1;k<n;k++){if(Math.max(Math.abs(a),Math.abs(b))>0x1.0p400){a=Math.scalb(a,-400);b=Math.scalb(b,-400);scale+=400;}double c=result(Math.sqrt(2.0/(k+1))*x*b-Math.sqrt((double)k/(k+1))*a);a=b;b=c;}if(b==0)return b;return Math.copySign(result(Math.exp(log+scale*Math.log(2)+Math.log(Math.abs(b)))),b);
    }
    public static double wavefunction(int n, double x) { return волновая_функция(n, x); }
    public static double дисперсия(int n) {
        require(n>=0);return n+.5;
    }
    public static double variance(int n) { return дисперсия(n); }

}
