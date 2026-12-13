package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ДинамикаБлоха {
    private ДинамикаБлоха() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(Вектор initial, double omega, double equilibrium, double t1, double t2, double time) {
        finite(omega,equilibrium,t1,t2,time);require(initial.size()==3&&t1>0&&t2>0&&time>=0);double[] a=initial.data();finite(a);double p=result(omega*time),e=Math.exp(-time/t2),c=Math.cos(p),s=Math.sin(p);return new Вектор(new double[]{result(e*(a[0]*c-a[1]*s)),result(e*(a[0]*s+a[1]*c)),result(equilibrium+(a[2]-equilibrium)*Math.exp(-time/t1))});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(Вектор initial, double omega, double equilibrium, double t1, double t2, double time) { return эволюция(initial, omega, equilibrium, t1, t2, time); }

}
