package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class НеявнаяДиффузия {
    private НеявнаяДиффузия() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(Вектор initial, double diffusion, double dx, double dt, int steps) {
        int n=initial.size();require(n>=3&&diffusion>=0&&dx>0&&dt>=0&&steps>=0);finite(diffusion,dx,dt);double r=result(.5*diffusion*dt/dx/dx);require(r<=Double.MAX_VALUE/4);double[] u=initial.data(),d=new double[n],c=new double[n],next=u.clone();finite(u);if(r==0)return initial;for(int i=1;i<n-1;i++){double pivot=1+2*r+r*c[i-1];c[i]=i==n-2?0:-r/pivot;}for(int k=0;k<steps;k++){иркут.наука.внутреннее.Ядро.cancel();for(int i=1;i<n-1;i++){double rhs=(1-2*r)*u[i]+r*(u[i-1]+u[i+1])+(i==1?r*u[0]:0)+(i==n-2?r*u[n-1]:0);d[i]=result((rhs+r*d[i-1])/(1+2*r+r*c[i-1]));}for(int i=n-2;i>=1;i--)next[i]=result(d[i]-c[i]*next[i+1]);double[] a=u;u=next;next=a;}return new Вектор(u);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(Вектор initial, double diffusion, double dx, double dt, int steps) { return эволюция(initial, diffusion, dx, dt, steps); }

}
