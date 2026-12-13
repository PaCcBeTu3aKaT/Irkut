package иркут.физика;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ПоляризацияСвета {
    private ПоляризацияСвета() {}

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор стокс(Вектор jones) { if(jones.size()!=4)throw new IllegalArgumentException();double a=jones.get(0),b=jones.get(1),c=jones.get(2),d=jones.get(3),x=a*a+b*b,y=c*c+d*d;return new Вектор(new double[]{x+y,x-y,2*(a*c+b*d),2*(b*c-a*d)}); }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор stokes(Вектор jones) { return стокс(jones); }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор поляризатор(Вектор jones, double angle) { if(jones.size()!=4||!Double.isFinite(angle))throw new IllegalArgumentException();double c=Math.cos(angle),s=Math.sin(angle),a=c*jones.get(0)+s*jones.get(2),b=c*jones.get(1)+s*jones.get(3);return new Вектор(new double[]{c*a,c*b,s*a,s*b}); }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор polarizer(Вектор jones, double angle) { return поляризатор(jones, angle); }
}
