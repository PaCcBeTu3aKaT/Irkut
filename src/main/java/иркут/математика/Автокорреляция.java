package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class Автокорреляция {
    private Автокорреляция() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор covariance(Вектор x, int lag, boolean unbiased) { int n=x.size();if(lag<0||lag>=n)throw new IllegalArgumentException();double mean=0;for(double a:x.data()){if(!Double.isFinite(a))throw new IllegalArgumentException();mean+=a/n;}double[] y=new double[lag+1];for(int k=0;k<=lag;k++){for(int i=0;i<n-k;i++)y[k]+=(x.get(i)-mean)*(x.get(i+k)-mean);y[k]/=unbiased?n-k:n;}return new Вектор(y); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор ковариация(Вектор x, int lag, boolean unbiased) { return covariance(x, lag, unbiased); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор correlation(Вектор x, int lag) { Вектор a=covariance(x,lag,false);if(!(a.get(0)>0))throw new IllegalArgumentException();return a.mul(1/a.get(0)); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор корреляция(Вектор x, int lag) { return correlation(x, lag); }
}
