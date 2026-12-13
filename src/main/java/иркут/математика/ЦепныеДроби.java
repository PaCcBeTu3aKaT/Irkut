package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class ЦепныеДроби {
    private ЦепныеДроби() {}

    private static BigInteger[] frac(String s){String[] a=s.split("/",-1);if(a.length!=2)throw new IllegalArgumentException("p/q");BigInteger p=new BigInteger(a[0]),q=new BigInteger(a[1]);if(q.signum()==0)throw new IllegalArgumentException("q=0");if(q.signum()<0){p=p.negate();q=q.negate();}return new BigInteger[]{p,q};}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String разложить(String fraction) { var v=frac(fraction);var p=v[0];var q=v[1];var s=new StringJoiner(",");while(q.signum()!=0){var a=p.divideAndRemainder(q);if(a[1].signum()<0){a[0]=a[0].subtract(BigInteger.ONE);a[1]=a[1].add(q);}s.add(a[0].toString());p=q;q=a[1];}return s.toString(); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String expand(String fraction) { return разложить(fraction); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String свернуть(String terms) { String[] a=terms.split(",",-1);BigInteger p=BigInteger.ONE,q=BigInteger.ZERO;for(int i=a.length-1;i>=0;i--){BigInteger t=new BigInteger(a[i]);if(i>0&&t.signum()<=0)throw new IllegalArgumentException("Коэффициент");var r=t.multiply(p).add(q);q=p;p=r;}return p+"/"+q; }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String convergent(String terms) { return свернуть(terms); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String корень(long rad) { if(rad<=0)throw new IllegalArgumentException("Радиканд");BigInteger n=BigInteger.valueOf(rad),a0=n.sqrt(),a=a0,m=BigInteger.ZERO,d=BigInteger.ONE;if(a0.pow(2).equals(n))return a0+";";StringJoiner out=new StringJoiner(",");do{if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();m=d.multiply(a).subtract(m);d=n.subtract(m.pow(2)).divide(d);a=a0.add(m).divide(d);out.add(a.toString());}while(!a.equals(a0.shiftLeft(1)));return a0+";"+out; }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String sqrtPeriodic(long rad) { return корень(rad); }
}
