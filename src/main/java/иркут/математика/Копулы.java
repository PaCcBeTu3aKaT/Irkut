package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class Копулы {
    private Копулы() {}
    private static void require(boolean ok){иркут.наука.внутреннее.Ядро.require(ok);}
    private static void finite(double... a){иркут.наука.внутреннее.Ядро.finite(a);}
    private static void uv(double u,double v){require(u>=0&&u<=1&&v>=0&&v<=1);}

    public static double клейтон(double u, double v, double theta) { uv(u,v);finite(theta);require(theta>0);if(u==0||v==0)return 0;double a=-theta*Math.log(u),b=-theta*Math.log(v),m=Math.max(a,b);if(m<.5)return Math.exp(-Math.log1p(Math.expm1(a)+Math.expm1(b))/theta);if(!Double.isFinite(m))return Math.min(u,v);return Math.exp(-(m+Math.log(Math.exp(a-m)+Math.exp(b-m)-Math.exp(-m)))/theta); }
    public static double clayton(double u, double v, double theta) { return клейтон(u, v, theta); }
    public static double гумбель(double u, double v, double theta) { uv(u,v);finite(theta);require(theta>=1);if(u==0||v==0)return 0;double a=-Math.log(u),b=-Math.log(v),m=Math.max(a,b);if(m==0)return 1;return Math.exp(-m*Math.pow(Math.pow(a/m,theta)+Math.pow(b/m,theta),1/theta)); }
    public static double gumbel(double u, double v, double theta) { return гумбель(u, v, theta); }
    public static double фарли_гумбель_моргенштерн(double u, double v, double theta) { uv(u,v);require(theta>=-1&&theta<=1);return u*v*(1+theta*(1-u)*(1-v)); }
    public static double fgm(double u, double v, double theta) { return фарли_гумбель_моргенштерн(u, v, theta); }
}
