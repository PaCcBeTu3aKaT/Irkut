package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class КритерийКолмогороваСмирнова {
    private КритерийКолмогороваСмирнова() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double статистика(Вектор a, Вектор b) {
        double[] x=a.data(),y=b.data();finite(x);finite(y);Arrays.sort(x);Arrays.sort(y);int i=0,j=0;double d=0;while(i<x.length||j<y.length){double t=i==x.length?y[j]:j==y.length?x[i]:Math.min(x[i],y[j]);while(i<x.length&&x[i]<=t)i++;while(j<y.length&&y[j]<=t)j++;d=Math.max(d,Math.abs((double)i/x.length-(double)j/y.length));}return d;
    }
    public static double statistic(Вектор a, Вектор b) { return статистика(a, b); }

}
