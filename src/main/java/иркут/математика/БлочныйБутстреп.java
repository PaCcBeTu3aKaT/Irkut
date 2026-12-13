package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class БлочныйБутстреп {
    private БлочныйБутстреп() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор means(Вектор data, int block, int replicates, long seed) { int n=data.size();if(block<1||block>n||replicates<1)throw new IllegalArgumentException();for(double x:data.data())if(!Double.isFinite(x))throw new IllegalArgumentException();Random rng=new Random(seed);double[] out=new double[replicates];for(int i=0;i<replicates;i++){Ядро.cancel();int j=0;while(j<n){int start=rng.nextInt(n);for(int k=0;k<block&&j<n;k++,j++)out[i]+=data.get((int)(((long)start+k)%n))/n;}}return new Вектор(out); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор средние(Вектор data, int block, int replicates, long seed) { return means(data, block, replicates, seed); }
}
