package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class МодельИзинга {

    private МодельИзинга() {}
    private static void check(Матрица a,double j,double h){if(a.rows()<2||a.cols()<2)throw new IllegalArgumentException("Периодическая решётка");Физика.конечное(j);Физика.конечное(h);for(double x:a.data())if(x!=1&&x!=-1)throw new IllegalArgumentException("Спин");}

    public static double энергия(Матрица spins, double coupling, double field) {
        check(spins,coupling,field);double s=0;for(int i=0;i<spins.rows();i++)for(int j=0;j<spins.cols();j++){double v=spins.get(i,j);s-=v*(coupling*(spins.get((i+1)%spins.rows(),j)+spins.get(i,(j+1)%spins.cols()))+field);}return Физика.конечное(s);
    }
    public static double energy(Матрица spins, double coupling, double field) { return энергия(spins, coupling, field); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица метрополис(Матрица spins, double coupling, double field, double thermalEnergy, long seed, int sweeps) {
        check(spins,coupling,field);Физика.неотрицательное(thermalEnergy);if(sweeps<0)throw new IllegalArgumentException("Шаги");double[] a=spins.data();int nx=spins.rows(),ny=spins.cols(),n=Math.multiplyExact(nx,ny);Random rng=new Random(seed);for(int sweep=0;sweep<sweeps;sweep++){СеткаРасчёта.cancel();for(int k=0;k<n;k++){int i=rng.nextInt(nx),j=rng.nextInt(ny),idx=i*ny+j;double delta=2*a[idx]*(coupling*(a[((i+1)%nx)*ny+j]+a[((i+nx-1)%nx)*ny+j]+a[i*ny+(j+1)%ny]+a[i*ny+(j+ny-1)%ny])+field);if(delta<=0||thermalEnergy>0&&rng.nextDouble()<Math.exp(-delta/thermalEnergy))a[idx]=-a[idx];}}return new Матрица(nx,ny,a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица metropolis(Матрица spins, double coupling, double field, double thermalEnergy, long seed, int sweeps) { return метрополис(spins, coupling, field, thermalEnergy, seed, sweeps); }
}
