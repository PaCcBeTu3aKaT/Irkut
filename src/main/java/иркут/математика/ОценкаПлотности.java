package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ОценкаПлотности {
    private ОценкаПлотности() {}
    private static void require(boolean ok){иркут.наука.внутреннее.Ядро.require(ok);}
    private static void finite(double... a){иркут.наука.внутреннее.Ядро.finite(a);}

    public static double гауссова(Вектор sample, double x, double bandwidth) { finite(x,bandwidth);require(bandwidth>0);double s=0;for(double v:sample.data()){finite(v);double z=(x-v)/bandwidth;s+=Math.exp(-.5*z*z);}return (s/sample.size())/Math.sqrt(2*Math.PI)/bandwidth; }
    public static double gaussian(Вектор sample, double x, double bandwidth) { return гауссова(sample, x, bandwidth); }
    public static double ширина_сильвермана(Вектор sample) { require(sample.size()>1);double mean=0,m2=0;int n=0;for(double v:sample.data()){finite(v);n++;double d=v-mean;mean+=d/n;m2+=d*(v-mean);}double s=Math.sqrt(m2/(n-1));require(s>0&&Double.isFinite(s));return 1.06*s*Math.pow(n,-.2); }
    public static double silvermanBandwidth(Вектор sample) { return ширина_сильвермана(sample); }
}
