package иркут.физика;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class АкустическиеГраницы {
    private АкустическиеГраницы() {}

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор коэффициенты(double z1, double z2) { if(!(z1>0&&z2>0&&Double.isFinite(z1)&&Double.isFinite(z2)))throw new IllegalArgumentException();double s=Math.max(z1,z2),a=z1/s,b=z2/s,r=(b-a)/(a+b),t=2*b/(a+b);return new Вектор(new double[]{r,t,r*r,4*a*b/((a+b)*(a+b))}); }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор normalIncidence(double z1, double z2) { return коэффициенты(z1, z2); }
}
