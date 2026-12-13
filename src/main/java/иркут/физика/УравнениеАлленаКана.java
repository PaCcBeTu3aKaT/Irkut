package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class УравнениеАлленаКана {
    private УравнениеАлленаКана() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(Вектор initial, Вектор sizes, Вектор spacing, double diffusivity, double rate, double dt, int steps) { int[] shape=Сетка.shape(sizes.data(),initial.size(),1);double[] h=spacing.data(),u=initial.data();Ядро.finite(diffusivity,rate,dt);Ядро.require(diffusivity>=0&&rate>=0&&dt>=0&&steps>=0&&h.length==shape.length);double c=0;for(double x:h){Ядро.require(x>0&&Double.isFinite(x));c+=2*diffusivity/x/x;}Ядро.require(dt*(c+2*rate)<=1);for(double x:u)Ядро.require(Math.abs(x)<=1);for(int k=0;k<steps;k++){Ядро.cancel();double[] l=Ядро.CPU.periodicLaplacian(u,shape,h);for(int i=0;i<u.length;i++)u[i]+=dt*(diffusivity*l[i]+rate*u[i]*(1-u[i]*u[i]));Ядро.finite(u);}return new Вектор(u); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(Вектор initial, Вектор sizes, Вектор spacing, double diffusivity, double rate, double dt, int steps) { return эволюция(initial, sizes, spacing, diffusivity, rate, dt, steps); }
}
