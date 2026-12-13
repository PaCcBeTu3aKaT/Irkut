package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ДиэлектрикДебая {
    private ДиэлектрикДебая() {}

    public static double поляризация(double old, double electric, double epsStatic, double epsInfinite, double relaxation, double dt) { Физика.конечное(old);Физика.конечное(electric);Физика.положительное(epsInfinite);if(!(epsStatic>=epsInfinite&&Double.isFinite(epsStatic)))throw new IllegalArgumentException("Проницаемость");double a=-Math.expm1(-Физика.неотрицательное(dt)/Физика.положительное(relaxation));double target=Физика.eps0*(epsStatic-epsInfinite)*electric;return Физика.конечное((1-a)*old+a*target); }
    public static double polarization(double old, double electric, double epsStatic, double epsInfinite, double relaxation, double dt) { return поляризация(old, electric, epsStatic, epsInfinite, relaxation, dt); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор проницаемость(double omega, double epsStatic, double epsInfinite, double relaxation) { Физика.неотрицательное(omega);Физика.положительное(epsInfinite);if(!(epsStatic>=epsInfinite&&Double.isFinite(epsStatic)))throw new IllegalArgumentException("Проницаемость");double x=omega*Физика.положительное(relaxation),d=epsStatic-epsInfinite,r,i;if(x>1){double z=1/x;r=d*z*z/(1+z*z);i=-d*z/(1+z*z);}else{r=d/(1+x*x);i=-d*x/(1+x*x);}return new Вектор(new double[]{epsInfinite+r,i}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор permittivity(double omega, double epsStatic, double epsInfinite, double relaxation) { return проницаемость(omega, epsStatic, epsInfinite, relaxation); }
}
