package иркут.математика;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
public final class ЧислаКаталана {
    private ЧислаКаталана(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String число(int n){Ядро.require(n>=0);java.math.BigInteger a=java.math.BigInteger.ONE;for(int k=0;k<n;k++){Ядро.cancel();a=a.multiply(java.math.BigInteger.valueOf(4L*k+2)).divide(java.math.BigInteger.valueOf(k+2L));}return a.toString();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String number(int n){return число(n);}
}
