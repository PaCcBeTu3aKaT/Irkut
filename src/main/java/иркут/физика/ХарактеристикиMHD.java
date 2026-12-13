package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class ХарактеристикиMHD {
    private ХарактеристикиMHD() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор speeds(double rho, double pressure, double gamma, double normalB, double transverseB) { Физика.положительное(rho);Физика.положительное(pressure);if(!(gamma>1&&Double.isFinite(gamma)))throw new IllegalArgumentException();double a=Math.sqrt(gamma*(pressure/rho)),b=normalB/Math.sqrt(rho),t=transverseB/Math.sqrt(rho),s=Math.max(a,Math.max(Math.abs(b),Math.abs(t)));if(!(s>0&&Double.isFinite(s)))throw new ArithmeticException();double x=a/s,y=b/s,z=t/s;double q=x*x+y*y+z*z,disc=Math.hypot(x*x-y*y-z*z,2*x*z);double f=Math.sqrt(.5*(q+disc)),slow=Math.abs(x*y)/f;return new Вектор(new double[]{s*f,s*slow,Math.abs(b)}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор скорости(double rho, double pressure, double gamma, double normalB, double transverseB) { return speeds(rho, pressure, gamma, normalB, transverseB); }
}
