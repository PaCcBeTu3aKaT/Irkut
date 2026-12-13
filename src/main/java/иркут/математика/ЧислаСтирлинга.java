package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class ЧислаСтирлинга {
    private ЧислаСтирлинга() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String second(int n, int k) { if(n<0||k<0)throw new IllegalArgumentException();if(k>n)return "0";java.math.BigInteger[] a=new java.math.BigInteger[k+1];Arrays.fill(a,java.math.BigInteger.ZERO);a[0]=java.math.BigInteger.ONE;for(int i=1;i<=n;i++){Ядро.cancel();for(int j=Math.min(i,k);j>=1;j--)a[j]=a[j].multiply(java.math.BigInteger.valueOf(j)).add(a[j-1]);a[0]=java.math.BigInteger.ZERO;}return a[k].toString(); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String второго_рода(int n, int k) { return second(n, k); }
}
