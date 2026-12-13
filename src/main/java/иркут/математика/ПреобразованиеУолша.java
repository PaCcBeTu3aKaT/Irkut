package иркут.математика;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ПреобразованиеУолша {
    private ПреобразованиеУолша() {}

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор преобразовать(Вектор v, boolean inverse) { double[] a=v.data();int n=a.length;if((n&(n-1))!=0)throw new IllegalArgumentException();for(int h=1;h<n;h*=2)for(int i=0;i<n;i+=2*h)for(int j=i;j<i+h;j++){double x=a[j],y=a[j+h];a[j]=x+y;a[j+h]=x-y;}if(inverse)for(int i=0;i<n;i++)a[i]/=n;return new Вектор(a); }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор transform(Вектор v, boolean inverse) { return преобразовать(v, inverse); }
}
