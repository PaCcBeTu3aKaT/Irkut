package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ДинамикаПузырька {
    private ДинамикаПузырька() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(double radius, double speed, double referenceRadius, double gasPressure, double ambientPressure, double density, double viscosity, double tension, double gamma, double dt, int steps) {
        finite(radius,speed,referenceRadius,gasPressure,ambientPressure,density,viscosity,tension,gamma,dt);require(radius>0&&referenceRadius>0&&gasPressure>=0&&ambientPressure>=0&&density>0&&viscosity>=0&&tension>=0&&gamma>0&&dt>=0&&steps>=0);double r=radius,v=speed;for(int i=0;i<steps;i++){иркут.наука.внутреннее.Ядро.cancel();double a=acc(r,v,referenceRadius,gasPressure,ambientPressure,density,viscosity,tension,gamma),v2=v+dt*a/2,b=acc(r+dt*v/2,v2,referenceRadius,gasPressure,ambientPressure,density,viscosity,tension,gamma),v3=v+dt*b/2,c=acc(r+dt*v2/2,v3,referenceRadius,gasPressure,ambientPressure,density,viscosity,tension,gamma),v4=v+dt*c,d=acc(r+dt*v3,v4,referenceRadius,gasPressure,ambientPressure,density,viscosity,tension,gamma);r=result(r+dt*(v+2*v2+2*v3+v4)/6);v=result(v+dt*(a+2*b+2*c+d)/6);if(r<=0)throw new ArithmeticException("Радиус");}return new Вектор(new double[]{r,v});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(double radius, double speed, double referenceRadius, double gasPressure, double ambientPressure, double density, double viscosity, double tension, double gamma, double dt, int steps) { return эволюция(radius, speed, referenceRadius, gasPressure, ambientPressure, density, viscosity, tension, gamma, dt, steps); }
    private static double acc(double r,double v,double r0,double pg,double pa,double rho,double mu,double sigma,double g){if(!(r>0&&Double.isFinite(r)))throw new ArithmeticException("Радиус");return result(((pg*Math.pow(r0/r,3*g)-pa-2*sigma/r-4*mu*v/r)/rho-1.5*v*v)/r);}
}
