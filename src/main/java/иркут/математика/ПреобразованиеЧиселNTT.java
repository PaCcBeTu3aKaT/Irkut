package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ПреобразованиеЧиселNTT {
    private ПреобразованиеЧиселNTT() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор свёртка(Вектор a, Вектор b) {
        int len=Math.addExact(a.size(),b.size())-1;require(len<=1<<23);int n=1;while(n<len)n*=2;long[] x=new long[n],y=new long[n];for(int i=0;i<a.size();i++)x[i]=coefficient(a.get(i));for(int i=0;i<b.size();i++)y[i]=coefficient(b.get(i));ntt(x,false);ntt(y,false);for(int i=0;i<n;i++)x[i]=x[i]*y[i]%P;ntt(x,true);double[] r=new double[len];for(int i=0;i<len;i++)r[i]=x[i];return new Вектор(r);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор convolve(Вектор a, Вектор b) { return свёртка(a, b); }
    private static final long P=998244353;
    private static long coefficient(double x){require(x==Math.rint(x)&&Math.abs(x)<=0x1.0p53);return Math.floorMod((long)x,P);}
    private static long power(long x,long n){long r=1;for(;n>0;n>>=1){if((n&1)!=0)r=r*x%P;x=x*x%P;}return r;}
    private static void ntt(long[] a,boolean inverse){int n=a.length;for(int i=1,j=0;i<n;i++){int b=n>>1;while((j&b)!=0){j^=b;b>>=1;}j^=b;if(i<j){long x=a[i];a[i]=a[j];a[j]=x;}}for(int l=2;l<=n;l*=2){long w=power(3,(P-1)/l);if(inverse)w=power(w,P-2);for(int i=0;i<n;i+=l){long z=1;for(int j=0;j<l/2;j++){long u=a[i+j],v=a[i+j+l/2]*z%P;a[i+j]=(u+v)%P;a[i+j+l/2]=(u-v+P)%P;z=z*w%P;}}}if(inverse){long inv=power(n,P-2);for(int i=0;i<n;i++)a[i]=a[i]*inv%P;}}
}
