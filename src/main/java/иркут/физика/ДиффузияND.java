package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ДиффузияND {

    private ДиффузияND() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(Вектор initial, Вектор sizes, Вектор spacing, Вектор diffusion, double dt, int steps) {
        int n=initial.size(),d=sizes.size();int[] shape=СеткаРасчёта.shape(sizes,n),stride=СеткаРасчёта.stride(shape);if(spacing.size()!=d||diffusion.size()!=n||steps<0)throw new IllegalArgumentException("Размер");Физика.неотрицательное(dt);double max=0,cfl=0;for(double v:diffusion.data())max=Math.max(max,Физика.неотрицательное(v));for(double dx:spacing.data()){Физика.положительное(dx);cfl+=max*dt/dx/dx;}if(!(2*cfl<=1))throw new IllegalArgumentException("Устойчивость");double[] a=initial.data(),b=new double[n];for(double v:a)Физика.конечное(v);for(int t=0;t<steps;t++){СеткаРасчёта.cancel();for(int i=0;i<n;i++){double q=0;for(int k=0;k<d;k++){int j=СеткаРасчёта.neighbor(i,k,1,shape,stride),l=СеткаРасчёта.neighbor(i,k,-1,shape,stride);double dx=spacing.get(k);q+=(.5*diffusion.get(i)+.5*diffusion.get(j))*dt/dx/dx*(a[j]-a[i])+(.5*diffusion.get(i)+.5*diffusion.get(l))*dt/dx/dx*(a[l]-a[i]);}b[i]=Физика.конечное(a[i]+q);}double[] x=a;a=b;b=x;}return new Вектор(a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(Вектор initial, Вектор sizes, Вектор spacing, Вектор diffusion, double dt, int steps) { return эволюция(initial, sizes, spacing, diffusion, dt, steps); }
}
