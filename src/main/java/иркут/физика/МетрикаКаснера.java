package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class МетрикаКаснера {
    private МетрикаКаснера() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор scale(Вектор exponents, double time) { if(exponents.size()!=3||!(time>0&&Double.isFinite(time)))throw new IllegalArgumentException();double a=0,b=0;for(double x:exponents.data()){a+=x;b+=x*x;}if(!(Math.abs(a-1)<1e-12&&Math.abs(b-1)<1e-12))throw new IllegalArgumentException();double[] v=exponents.data();for(int i=0;i<3;i++)v[i]=Math.pow(time,v[i]);return new Вектор(v); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор масштаб(Вектор exponents, double time) { return scale(exponents, time); }
}
