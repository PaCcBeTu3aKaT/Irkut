package иркут.математика;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ЭмпирическоеРаспределение {
    private ЭмпирическоеРаспределение() {}

    public static double вероятность(Вектор sample, double x) { if(Double.isNaN(x))throw new IllegalArgumentException();int k=0;for(double a:sample.data()){if(!Double.isFinite(a))throw new IllegalArgumentException();if(a<=x)k++;}return (double)k/sample.size(); }
    public static double cdf(Вектор sample, double x) { return вероятность(sample, x); }
    public static double квантиль(Вектор sample, double p) { if(!(p>=0&&p<=1))throw new IllegalArgumentException();double[] a=sample.data();for(double x:a)if(!Double.isFinite(x))throw new IllegalArgumentException();Arrays.sort(a);return a[Math.max(0,(int)Math.ceil(p*a.length)-1)]; }
    public static double quantile(Вектор sample, double p) { return квантиль(sample, p); }
}
