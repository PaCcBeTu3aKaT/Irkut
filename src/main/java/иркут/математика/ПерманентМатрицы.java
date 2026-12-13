package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ПерманентМатрицы {
    private ПерманентМатрицы() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String точный(Матрица a, long budget) { int n=a.rows();Ядро.require(a.cols()==n&&n<63&&budget>0);long count=1L<<n;Ядро.require(count-1<=budget);BigInteger[][] q=new BigInteger[n][n];for(int i=0;i<n;i++)for(int j=0;j<n;j++){double x=a.get(i,j);Ядро.require(Double.isFinite(x)&&Math.abs(x)<=0x1p53&&x==Math.rint(x));q[i][j]=BigInteger.valueOf((long)x);}BigInteger[] sums=new BigInteger[n];Arrays.fill(sums,BigInteger.ZERO);BigInteger total=BigInteger.ZERO;long prev=0;for(long k=1;k<count;k++){Ядро.cancel();long gray=k^(k>>>1),diff=gray^prev;int col=Long.numberOfTrailingZeros(diff);boolean add=(gray&diff)!=0;BigInteger product=BigInteger.ONE;for(int i=0;i<n;i++){sums[i]=add?sums[i].add(q[i][col]):sums[i].subtract(q[i][col]);product=product.multiply(sums[i]);}total=((n-Long.bitCount(gray))&1)==0?total.add(product):total.subtract(product);prev=gray;}return total.toString(); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static String exact(Матрица a, long budget) { return точный(a, budget); }
}
