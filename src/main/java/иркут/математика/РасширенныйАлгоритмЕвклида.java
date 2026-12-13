package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class РасширенныйАлгоритмЕвклида {
    private РасширенныйАлгоритмЕвклида() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String коэффициенты(String a, String b) {
        BigInteger r=new BigInteger(a),q=new BigInteger(b),s=BigInteger.ONE,t=BigInteger.ZERO,u=BigInteger.ZERO,v=BigInteger.ONE;while(q.signum()!=0){BigInteger k=r.divide(q),next=r.subtract(k.multiply(q));r=q;q=next;next=s.subtract(k.multiply(t));s=t;t=next;next=u.subtract(k.multiply(v));u=v;v=next;}if(r.signum()<0){r=r.negate();s=s.negate();u=u.negate();}return r+","+s+","+u;
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String bezout(String a, String b) { return коэффициенты(a, b); }

}
