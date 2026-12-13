package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class УравнениеКурамото {
    private УравнениеКурамото() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double порядок(Вектор phase) {
        double s=0,c=0;for(double p:phase.data()){finite(p);s+=Math.sin(p);c+=Math.cos(p);}return Math.hypot(s,c)/phase.size();
    }
    public static double order(Вектор phase) { return порядок(phase); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(Вектор phase, Вектор frequency, double coupling, double step, int steps) {
        finite(coupling,step);require(step>0&&steps>=0&&phase.size()==frequency.size());double[] x=phase.data(),w=frequency.data(),k=new double[x.length],l=k.clone(),m=k.clone(),n=k.clone(),t=k.clone();finite(x);finite(w);for(int it=0;it<steps;it++){иркут.наука.внутреннее.Ядро.cancel();rhs(x,w,coupling,k);for(int i=0;i<x.length;i++)t[i]=x[i]+step*k[i]/2;rhs(t,w,coupling,l);for(int i=0;i<x.length;i++)t[i]=x[i]+step*l[i]/2;rhs(t,w,coupling,m);for(int i=0;i<x.length;i++)t[i]=x[i]+step*m[i];rhs(t,w,coupling,n);for(int i=0;i<x.length;i++)x[i]=result(x[i]+step/6*(k[i]+2*l[i]+2*m[i]+n[i]));}return new Вектор(x);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(Вектор phase, Вектор frequency, double coupling, double step, int steps) { return эволюция(phase, frequency, coupling, step, steps); }
    private static void rhs(double[] x,double[] w,double k,double[] out){double s=0,c=0;for(double a:x){s+=Math.sin(a);c+=Math.cos(a);}s/=x.length;c/=x.length;for(int i=0;i<x.length;i++)out[i]=result(w[i]+k*(s*Math.cos(x[i])-c*Math.sin(x[i])));}
}
