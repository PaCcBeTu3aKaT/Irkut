package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ЧислаБелла {
    private ЧислаБелла() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String число(int n) {
        require(n>=0);BigInteger[] a={BigInteger.ONE};for(int i=1;i<=n;i++){иркут.наука.внутреннее.Ядро.cancel();BigInteger[] b=new BigInteger[i+1];b[0]=a[i-1];for(int j=1;j<=i;j++)b[j]=b[j-1].add(a[j-1]);a=b;}return a[0].toString();
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String number(int n) { return число(n); }

}
