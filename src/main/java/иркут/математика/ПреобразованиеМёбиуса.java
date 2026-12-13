package иркут.математика;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ПреобразованиеМёбиуса {
    private ПреобразованиеМёбиуса() {}

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор подмножества(Вектор values, boolean inverse) { double[] a=values.data();int n=a.length;if((n&(n-1))!=0)throw new IllegalArgumentException();for(int b=1;b<n;b*=2)for(int i=0;i<n;i++)if((i&b)!=0)a[i]+= (inverse?-1:1)*a[i^b];return new Вектор(a); }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор subsets(Вектор values, boolean inverse) { return подмножества(values, inverse); }
}
