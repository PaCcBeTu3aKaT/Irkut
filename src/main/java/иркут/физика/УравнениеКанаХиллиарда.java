package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class УравнениеКанаХиллиарда {
    private УравнениеКанаХиллиарда() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(Вектор initial, Вектор sizes, Вектор spacing, double mobility, double gradient, double dt, int steps) { int[] shape=Сетка.shape(sizes.data(),initial.size(),1);double[] h=spacing.data(),u=initial.data();Ядро.finite(mobility,gradient,dt);Ядро.require(mobility>=0&&gradient>=0&&dt>=0&&steps>=0&&h.length==shape.length);double spectral=0;for(double x:h){Ядро.require(x>0&&Double.isFinite(x));spectral+=4/x/x;}for(int k=0;k<steps;k++){Ядро.cancel();double max=0;for(double x:u)max=Math.max(max,Math.abs(x));Ядро.require(dt*mobility*spectral*(1+3*max*max+gradient*spectral)<=1);double[] l=Ядро.CPU.periodicLaplacian(u,shape,h);for(int i=0;i<u.length;i++)l[i]=u[i]*u[i]*u[i]-u[i]-gradient*l[i];l=Ядро.CPU.periodicLaplacian(l,shape,h);for(int i=0;i<u.length;i++)u[i]+=dt*mobility*l[i];Ядро.finite(u);}Ядро.finite(u);return new Вектор(u); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(Вектор initial, Вектор sizes, Вектор spacing, double mobility, double gradient, double dt, int steps) { return эволюция(initial, sizes, spacing, mobility, gradient, dt, steps); }
}
