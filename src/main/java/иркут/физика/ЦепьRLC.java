package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ЦепьRLC {
    private ЦепьRLC() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(double charge, double current, double resistance, double inductance, double capacitance, double voltage, double dt, int steps) {
        finite(charge,current,resistance,inductance,capacitance,voltage,dt);require(resistance>=0&&inductance>0&&capacitance>0&&dt>=0&&steps>=0);double q=charge,i=current;for(int k=0;k<steps;k++){иркут.наука.внутреннее.Ядро.cancel();double a=acc(q,i,resistance,inductance,capacitance,voltage),b=acc(q+dt*i/2,i+dt*a/2,resistance,inductance,capacitance,voltage),j=i+dt*a/2,h=i+dt*b/2,e=acc(q+dt*j/2,h,resistance,inductance,capacitance,voltage),l=i+dt*e,f=acc(q+dt*h,l,resistance,inductance,capacitance,voltage);q=result(q+dt*(i+2*j+2*h+l)/6);i=result(i+dt*(a+2*b+2*e+f)/6);}return new Вектор(new double[]{q,i});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(double charge, double current, double resistance, double inductance, double capacitance, double voltage, double dt, int steps) { return эволюция(charge, current, resistance, inductance, capacitance, voltage, dt, steps); }
    public static double энергия(double charge, double current, double inductance, double capacitance) {
        finite(charge,current,inductance,capacitance);require(inductance>0&&capacitance>0);return result(.5*(charge/capacitance*charge+inductance*current*current));
    }
    public static double energy(double charge, double current, double inductance, double capacitance) { return энергия(charge, current, inductance, capacitance); }
    private static double acc(double q,double i,double r,double l,double c,double v){return (v-r*i-q/c)/l;}
}
