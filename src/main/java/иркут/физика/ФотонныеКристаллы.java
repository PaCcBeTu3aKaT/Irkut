package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ФотонныеКристаллы {
    private ФотонныеКристаллы() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double след_блоха(double waveNumber, double index1, double width1, double index2, double width2) {
        finite(waveNumber,index1,width1,index2,width2);require(waveNumber>=0&&index1>0&&index2>0&&width1>=0&&width2>=0);double a=result(waveNumber*index1*width1),b=result(waveNumber*index2*width2);return result(Math.cos(a)*Math.cos(b)-.5*(index1/index2+index2/index1)*Math.sin(a)*Math.sin(b));
    }
    public static double blochTrace(double waveNumber, double index1, double width1, double index2, double width2) { return след_блоха(waveNumber, index1, width1, index2, width2); }
    public static double затухание(double trace, double period) {
        finite(trace,period);require(period>0);double x=Math.abs(trace);return x<=1?0:result((Math.log(x)+Math.log1p(Math.sqrt((1-1/x)*(1+1/x))))/period);
    }
    public static double attenuation(double trace, double period) { return затухание(trace, period); }

}
