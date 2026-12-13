package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class МетодМонтеКарло {
    private МетодМонтеКарло() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор integrate(DoubleUnaryOperator f, double a, double b, int samples, long seed) { if(samples<2||!Double.isFinite(a)||!Double.isFinite(b)||!Double.isFinite(b-a))throw new IllegalArgumentException();var r=new SplittableRandom(seed);double mean=0,m2=0;for(int i=1;i<=samples;i++){double v=f.applyAsDouble(a+(b-a)*r.nextDouble()),d=v-mean;mean+=d/i;m2+=d*(v-mean);}return new Вектор(new double[]{(b-a)*mean,Math.abs(b-a)*Math.sqrt(m2/(samples-1)/samples)}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор интегрировать(DoubleUnaryOperator f, double a, double b, int samples, long seed) { return integrate(f, a, b, samples, seed); }
}
