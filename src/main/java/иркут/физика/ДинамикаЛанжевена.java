package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;

public final class ДинамикаЛанжевена {
    private ДинамикаЛанжевена() {}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица баоаб(Матрица initial, Матрица params, double box, double cutoff, double temperature, double friction, double dt, int steps, long seed) {
        Физика.неотрицательное(temperature);Физика.неотрицательное(friction);Физика.неотрицательное(dt);if(steps<0)throw new IllegalArgumentException("Число шагов");int n=initial.rows();double[] a=МолекулярнаяСистема.validateFlat(initial,params,box,cutoff),f=new double[n*3];МолекулярнаяСистема.interactionsFlat(a,n,params,box,cutoff,f);Random rng=new Random(seed);double damp=Math.exp(-friction*dt),var=-Math.expm1(-2*friction*dt);for(int s=0;s<steps;s++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();for(int i=0;i<n;i++){int o=i*6,fo=i*3;double mass=params.get(i,0),noise=Math.sqrt(var*Физика.kB*temperature/mass);for(int k=0;k<3;k++){a[o+k+3]+=dt*.5*f[fo+k]/mass;a[o+k]=МолекулярнаяСистема.wrap(Физика.конечное(a[o+k]+dt*.5*a[o+k+3]),box);a[o+k+3]=Физика.конечное(damp*a[o+k+3]+noise*rng.nextGaussian());a[o+k]=МолекулярнаяСистема.wrap(Физика.конечное(a[o+k]+dt*.5*a[o+k+3]),box);f[fo+k]=0;}}МолекулярнаяСистема.interactionsFlat(a,n,params,box,cutoff,f);for(int i=0;i<n;i++){int o=i*6,fo=i*3;double mass=params.get(i,0);for(int k=0;k<3;k++)a[o+k+3]=Физика.конечное(a[o+k+3]+dt*.5*f[fo+k]/mass);}}return new Матрица(n,6,a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица baoab(Матрица initial, Матрица params, double box, double cutoff, double temperature, double friction, double dt, int steps, long seed) { return баоаб(initial, params, box, cutoff, temperature, friction, dt, steps, seed); }

}
