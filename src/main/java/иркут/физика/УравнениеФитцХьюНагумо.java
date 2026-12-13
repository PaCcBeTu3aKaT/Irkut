package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class УравнениеФитцХьюНагумо {
    private УравнениеФитцХьюНагумо() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюция(Матрица initial, Вектор sizes, Вектор spacing, double diffusion, double a, double b, double epsilon, double current, double dt, int steps) { Ядро.finite(diffusion,a,b,epsilon,current,dt);Ядро.require(initial.cols()==2&&diffusion>=0&&epsilon>0&&dt>=0&&steps>=0);int n=initial.rows();int[] sh=Сетка.shape(sizes.data(),n,1);double[] h=spacing.data(),u=new double[n],v=new double[n];Ядро.require(h.length==sh.length);double c=0;for(double x:h){Ядро.require(x>0&&Double.isFinite(x));c+=2*diffusion/x/x;}Ядро.require(dt*c<=1);for(int i=0;i<n;i++){u[i]=initial.get(i,0);v[i]=initial.get(i,1);}Ядро.finite(u);Ядро.finite(v);for(int k=0;k<steps;k++){Ядро.cancel();double[] l=Ядро.CPU.periodicLaplacian(u,sh,h);for(int i=0;i<n;i++){double x=u[i],y=v[i];u[i]+=dt*(diffusion*l[i]+x-x*x*x/3-y+current);v[i]+=dt*epsilon*(x+a-b*y);}Ядро.finite(u);Ядро.finite(v);}double[] out=new double[Math.multiplyExact(n,2)];for(int i=0;i<n;i++){out[i*2]=u[i];out[i*2+1]=v[i];}return new Матрица(n,2,out); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolve(Матрица initial, Вектор sizes, Вектор spacing, double diffusion, double a, double b, double epsilon, double current, double dt, int steps) { return эволюция(initial, sizes, spacing, diffusion, a, b, epsilon, current, dt, steps); }
}
