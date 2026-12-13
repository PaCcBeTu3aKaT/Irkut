package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class УравнениеСинусГордона {
    private УравнениеСинусГордона() {}
    private static void require(boolean ok){иркут.наука.внутреннее.Ядро.require(ok);}
    private static void finite(double... a){иркут.наука.внутреннее.Ядро.finite(a);}
    private static double[] forceFlat(double[] a,int n,double c,double m,double dx){double[] f=new double[n];double k=Math.pow(c/dx,2),m2=m*m;for(int i=0;i<n;i++)f[i]=k*(a[((i+1)%n)*2]-2*a[i*2]+a[((i+n-1)%n)*2])-m2*Math.sin(a[i*2]);return f;}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюция(Матрица state, double c, double mass, double dx, double dt, int steps) { require(state.cols()==2&&c>=0&&mass>=0&&dx>0&&steps>=0);finite(c,mass,dx,dt);require(Math.abs(dt)*Math.hypot(2*c/dx,mass)<=2);int n=state.rows();double[] a=state.data();finite(a);for(int k=0;k<steps;k++){double[] f=forceFlat(a,n,c,mass,dx);for(int i=0;i<n;i++){int o=i*2;a[o+1]+=.5*dt*f[i];a[o]+=dt*a[o+1];}f=forceFlat(a,n,c,mass,dx);for(int i=0;i<n;i++){int o=i*2;a[o+1]+=.5*dt*f[i];finite(a[o],a[o+1]);}}return new Матрица(n,2,a); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolve(Матрица state, double c, double mass, double dx, double dt, int steps) { return эволюция(state, c, mass, dx, dt, steps); }
    public static double энергия(Матрица state, double c, double mass, double dx) { require(state.cols()==2&&c>=0&&mass>=0&&dx>0);finite(c,mass,dx);double s=0;for(int i=0;i<state.rows();i++){double u=state.get(i,0),v=state.get(i,1),g=(state.get((i+1)%state.rows(),0)-u)/dx;s+=.5*(v*v+c*c*g*g)+2*mass*mass*Math.pow(Math.sin(u*.5),2);}return dx*s; }
    public static double energy(Матрица state, double c, double mass, double dx) { return энергия(state, c, mass, dx); }
}
