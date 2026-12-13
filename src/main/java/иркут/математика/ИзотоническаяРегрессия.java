package иркут.математика;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ИзотоническаяРегрессия {
    private ИзотоническаяРегрессия() {}

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор приближение(Вектор y, Вектор weights) { int n=y.size();if(weights.size()!=n)throw new IllegalArgumentException();double[] a=new double[n],w=new double[n],out=new double[n];int[] end=new int[n];int k=0;for(int i=0;i<n;i++){double x=y.get(i),z=weights.get(i);if(!(z>0&&Double.isFinite(z)&&Double.isFinite(x)))throw new IllegalArgumentException();a[k]=x;w[k]=z;end[k++]=i+1;while(k>1&&a[k-2]>a[k-1]){double s=w[k-2]+w[k-1];if(!Double.isFinite(s))throw new ArithmeticException();a[k-2]=a[k-2]*(w[k-2]/s)+a[k-1]*(w[k-1]/s);w[k-2]=s;end[k-2]=end[k-1];k--;}}int start=0;for(int i=0;i<k;i++){Arrays.fill(out,start,end[i],a[i]);start=end[i];}return new Вектор(out); }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор fit(Вектор y, Вектор weights) { return приближение(y, weights); }
}
