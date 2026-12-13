package иркут.математика;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
public final class ЭкспоненциальноеСглаживание {
    private ЭкспоненциальноеСглаживание(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор сгладить(Вектор x, double alpha){Ядро.require(alpha>=0&&alpha<=1);double[] a=x.data();Ядро.finite(a);for(int i=1;i<a.length;i++)a[i]=alpha*a[i]+(1-alpha)*a[i-1];return new Вектор(a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор smooth(Вектор x, double alpha){return сгладить(x, alpha);}
}
