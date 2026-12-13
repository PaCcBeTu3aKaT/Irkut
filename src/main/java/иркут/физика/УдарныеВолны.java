package иркут.физика;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class УдарныеВолны {
    private УдарныеВолны() {}

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор нормальный_скачок(double mach, double gamma) { if(!(mach>=1&&gamma>1&&Double.isFinite(mach)&&Double.isFinite(gamma)))throw new IllegalArgumentException();double z=mach*mach,r=(gamma+1)*z/((gamma-1)*z+2),p=1+2*gamma/(gamma+1)*(z-1);return new Вектор(new double[]{r,p,p/r,Math.sqrt((1+(gamma-1)*z/2)/(gamma*z-(gamma-1)/2))}); }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор normalShock(double mach, double gamma) { return нормальный_скачок(mach, gamma); }
}
