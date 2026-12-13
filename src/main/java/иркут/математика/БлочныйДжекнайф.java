package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class БлочныйДжекнайф {
    private БлочныйДжекнайф() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор mean(Вектор sample, int block) { int n=sample.size();if(block<1||n%block!=0||n/block<2)throw new IllegalArgumentException();int k=n/block;double[] a=new double[k];double mean=0;for(int i=0;i<n;i++){double x=sample.get(i);if(!Double.isFinite(x))throw new IllegalArgumentException();a[i/block]+=x/block;mean+=x/n;}double s=0;for(double x:a)s+=(x-mean)*(x-mean);return new Вектор(new double[]{mean,Math.sqrt(s/k/(k-1))}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор среднее(Вектор sample, int block) { return mean(sample, block); }
}
