package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class БетаБиномиальноеРаспределение {
    private БетаБиномиальноеРаспределение() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор вероятности(int n, double a, double b) {
        require(n>=0&&a>0&&b>0);finite(a,b);double[] p=new double[Math.addExact(n,1)];double max=0;for(int k=0;k<n;k++){p[k+1]=p[k]+Math.log(n-k)-Math.log(k+1.0)+Math.log(k+a)-Math.log(n-k-1+b);max=Math.max(max,p[k+1]);}double sum=0;for(int k=0;k<=n;k++){p[k]=Math.exp(p[k]-max);sum+=p[k];}for(int k=0;k<=n;k++)p[k]/=sum;return new Вектор(p);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор probabilities(int n, double a, double b) { return вероятности(n, a, b); }
    public static double среднее(int n, double a, double b) {
        require(n>=0&&a>0&&b>0);finite(a,b);return n*(a>=b?1/(1+b/a):(a/b)/(1+a/b));
    }
    public static double mean(int n, double a, double b) { return среднее(n, a, b); }

}
