package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class МодельКарро {
    private МодельКарро() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double вязкость(double shear, double zero, double infinite, double time, double exponent, double transition) {
        finite(shear,zero,infinite,time,exponent,transition);require(zero>=infinite&&infinite>=0&&time>=0&&exponent>0&&exponent<=1&&transition>0);if(time==0||shear==0||exponent==1)return zero;double log=Math.log(time)+Math.log(Math.abs(shear)),z=transition*log,power=z>0?(exponent-1)*log+((exponent-1)*Math.log1p(Math.exp(-z)))/transition:((exponent-1)*Math.log1p(Math.exp(z)))/transition;return result(infinite+(zero-infinite)*Math.exp(power));
    }
    public static double viscosity(double shear, double zero, double infinite, double time, double exponent, double transition) { return вязкость(shear, zero, infinite, time, exponent, transition); }
    public static double напряжение(double shear, double zero, double infinite, double time, double exponent, double transition) {
        return result(shear*viscosity(shear,zero,infinite,time,exponent,transition));
    }
    public static double stress(double shear, double zero, double infinite, double time, double exponent, double transition) { return напряжение(shear, zero, infinite, time, exponent, transition); }

}
