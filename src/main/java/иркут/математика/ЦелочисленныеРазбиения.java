package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ЦелочисленныеРазбиения {

    private ЦелочисленныеРазбиения() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String количество(int n) {
        if(n<0)throw new IllegalArgumentException("n");BigInteger[] p=new BigInteger[Math.addExact(n,1)];Arrays.fill(p,BigInteger.ZERO);p[0]=BigInteger.ONE;for(int i=1;i<=n;i++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();BigInteger s=BigInteger.ZERO;for(long k=1;;k++){long a=k*(3*k-1)/2,b=k*(3*k+1)/2;if(a>i)break;BigInteger q=p[i-(int)a];if(b<=i)q=q.add(p[i-(int)b]);s=k%2==1?s.add(q):s.subtract(q);}p[i]=s;}return p[n].toString();
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String count(int n) { return количество(n); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String ограниченное(int n, int maxPart) {
        if(n<0||maxPart<0)throw new IllegalArgumentException("n");BigInteger[] p=new BigInteger[Math.addExact(n,1)];Arrays.fill(p,BigInteger.ZERO);p[0]=BigInteger.ONE;for(int k=1;k<=Math.min(n,maxPart);k++)for(int i=k;i<=n;i++)p[i]=p[i].add(p[i-k]);return p[n].toString();
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String restricted(int n, int maxPart) { return ограниченное(n, maxPart); }
}
