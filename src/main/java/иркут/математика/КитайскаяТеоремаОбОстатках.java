package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class КитайскаяТеоремаОбОстатках {
    private КитайскаяТеоремаОбОстатках() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String объединить(String r1, String m1, String r2, String m2) {
        BigInteger a=new BigInteger(r1),b=new BigInteger(r2),m=new BigInteger(m1),n=new BigInteger(m2);require(m.signum()>0&&n.signum()>0);BigInteger g=m.gcd(n),d=b.subtract(a);if(!d.mod(g).equals(BigInteger.ZERO))throw new ArithmeticException("Несовместимые сравнения");BigInteger q=n.divide(g),l=m.multiply(q),k=q.equals(BigInteger.ONE)?BigInteger.ZERO:d.divide(g).multiply(m.divide(g).modInverse(q)).mod(q);return a.add(m.multiply(k)).mod(l)+","+l;
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String combine(String r1, String m1, String r2, String m2) { return объединить(r1, m1, r2, m2); }

}
