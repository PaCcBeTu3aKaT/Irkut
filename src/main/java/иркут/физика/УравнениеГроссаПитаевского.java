package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class УравнениеГроссаПитаевского {
    private УравнениеГроссаПитаевского() {}
    private static void require(boolean ok){иркут.наука.внутреннее.Ядро.require(ok);}
    private static void finite(double... a){иркут.наука.внутреннее.Ядро.finite(a);}
    private static void rotate(double[] a,int i,double p){finite(p);double c=Math.cos(p),s=Math.sin(p),r=a[i],v=a[i+1];a[i]=c*r-s*v;a[i+1]=s*r+c*v;}
    private static void phase(double[] a,Вектор v,double g,double dt){for(int i=0;i<v.size();i++){double n=a[2*i]*a[2*i]+a[2*i+1]*a[2*i+1];rotate(a,2*i,-dt*(v.get(i)+g*n));}}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюция(Матрица state, Вектор potential, double mass, double interaction, double dx, double dt, int steps) { int n=state.rows();require(state.cols()==2&&potential.size()==n&&(n&(n-1))==0&&mass>0&&dx>0&&steps>=0);finite(mass,interaction,dx,dt);double[] a=state.data();finite(a);finite(potential.data());for(int s=0;s<steps;s++){phase(a,potential,interaction,dt/2);double[] b=БыстроеФурье.преобразовать(new Матрица(n,2,a),false).data();for(int i=0;i<n;i++){double k=2*Math.PI*(i<=n/2?i:i-n)/(n*dx);rotate(b,2*i,-dt*k*k/(2*mass));}a=БыстроеФурье.преобразовать(new Матрица(n,2,b),true).data();phase(a,potential,interaction,dt/2);}return new Матрица(n,2,a); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolve(Матрица state, Вектор potential, double mass, double interaction, double dx, double dt, int steps) { return эволюция(state, potential, mass, interaction, dx, dt, steps); }
}
