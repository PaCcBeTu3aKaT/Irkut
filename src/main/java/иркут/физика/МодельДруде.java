package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class МодельДруде {
    private МодельДруде() {}
    private static void require(boolean ok){иркут.наука.внутреннее.Ядро.require(ok);}
    private static void finite(double... a){иркут.наука.внутреннее.Ядро.finite(a);}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор проводимость(double density, double charge, double mass, double relaxation, double omega) { finite(density,charge,mass,relaxation,omega);require(density>=0&&mass>0&&relaxation>0);double s=density*charge*charge*relaxation/mass,x=omega*relaxation,a=1/Math.hypot(1,x);return new Вектор(new double[]{s*a*a,s*a*(x*a)}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор conductivity(double density, double charge, double mass, double relaxation, double omega) { return проводимость(density, charge, mass, relaxation, omega); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор проницаемость(double plasmaFrequency, double damping, double omega, double background) { finite(plasmaFrequency,damping,omega,background);require(plasmaFrequency>=0&&damping>=0&&omega>0);double r=plasmaFrequency/Math.hypot(omega,damping);return new Вектор(new double[]{background-r*r,r*r*(damping/omega)}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор permittivity(double plasmaFrequency, double damping, double omega, double background) { return проницаемость(plasmaFrequency, damping, omega, background); }
}
