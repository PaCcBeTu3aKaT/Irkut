package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class УравнениеКортевегаДеФриза {
    private УравнениеКортевегаДеФриза() {}
    private static void require(boolean ok){иркут.наука.внутреннее.Ядро.require(ok);}
    private static void finite(double... a){иркут.наука.внутреннее.Ядро.finite(a);}
    private static double[] stage(double[] x,double[] f,double h){double[] r=x.clone();for(int i=0;i<r.length;i++)r[i]+=h*f[i];return r;}
    private static double[] rhs(double[] u,double dx,double d){int n=u.length;double[] r=new double[n];for(int i=0;i<n;i++){double a=u[(i+n-2)%n],b=u[(i+n-1)%n],c=u[(i+1)%n],e=u[(i+2)%n];r[i]=-3*(c-b)*(c+b)/(2*dx)-d*(e-2*c+2*b-a)/(2*dx*dx*dx);}return r;}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(Вектор initial, double dx, double dispersion, double dt, int steps) { finite(dx,dispersion,dt);require(dx>0&&steps>=0&&initial.size()>=5);double[] u=initial.data();finite(u);for(int s=0;s<steps;s++){double[] a=rhs(u,dx,dispersion),b=rhs(stage(u,a,dt*.5),dx,dispersion),c=rhs(stage(u,b,dt*.5),dx,dispersion),d=rhs(stage(u,c,dt),dx,dispersion);for(int i=0;i<u.length;i++)u[i]+=dt/6*(a[i]+2*b[i]+2*c[i]+d[i]);finite(u);}return new Вектор(u); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(Вектор initial, double dx, double dispersion, double dt, int steps) { return эволюция(initial, dx, dispersion, dt, steps); }
}
