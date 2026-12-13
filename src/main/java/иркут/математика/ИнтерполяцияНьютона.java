package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class ИнтерполяцияНьютона {
    private ИнтерполяцияНьютона() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор coefficients(Вектор x, Вектор y) { int n=x.size();if(y.size()!=n)throw new IllegalArgumentException();double[] a=y.data();for(int k=1;k<n;k++)for(int i=n-1;i>=k;i--){double d=x.get(i)-x.get(i-k);if(d==0)throw new IllegalArgumentException("Повтор узла");a[i]=(a[i]-a[i-1])/d;if(!Double.isFinite(a[i]))throw new ArithmeticException();}return new Вектор(a); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор коэффициенты(Вектор x, Вектор y) { return coefficients(x, y); }
    public static double evaluate(Вектор x, Вектор a, double t) { int n=x.size();if(a.size()!=n)throw new IllegalArgumentException();double s=a.get(n-1);for(int i=n-2;i>=0;i--)s=s*(t-x.get(i))+a.get(i);return s; }
    public static double вычислить(Вектор x, Вектор a, double t) { return evaluate(x, a, t); }
}
