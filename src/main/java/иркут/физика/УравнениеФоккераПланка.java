package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class УравнениеФоккераПланка {
    private УравнениеФоккераПланка() {}
    private static void require(boolean ok){иркут.наука.внутреннее.Ядро.require(ok);}
    private static void finite(double... a){иркут.наука.внутреннее.Ядро.finite(a);}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(Вектор initial, Вектор drift, Вектор diffusion, double dx, double dt, int steps) { int n=initial.size();require(drift.size()==n&&diffusion.size()==n&&dx>0&&dt>=0&&steps>=0);finite(dx,dt);double[] p=initial.data(),d=diffusion.data(),v=drift.data();finite(p);finite(d);finite(v);for(int i=0;i<n;i++){require(p[i]>=0&&d[i]>=0);double vr=i<n-1?.5*(v[i]+v[i+1]):0,vl=i>0?.5*(v[i-1]+v[i]):0;require(dt*(Math.max(0,vr)-Math.min(0,vl))/dx+dt*d[i]*((i>0?1:0)+(i<n-1?1:0))/(dx*dx)<=1);}double[] f=new double[n+1];for(int k=0;k<steps;k++){for(int i=1;i<n;i++){double a=.5*(v[i-1]+v[i]);f[i]=a*(a>=0?p[i-1]:p[i])-(d[i]*p[i]-d[i-1]*p[i-1])/dx;}for(int i=0;i<n;i++){p[i]-=dt/dx*(f[i+1]-f[i]);if(p[i]<0&&p[i]>-1e-14)p[i]=0;finite(p[i]);}}return new Вектор(p); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(Вектор initial, Вектор drift, Вектор diffusion, double dx, double dt, int steps) { return эволюция(initial, drift, diffusion, dx, dt, steps); }
}
