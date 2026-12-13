package иркут.математика;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ТрёхдиагональныеСистемы {
    private ТрёхдиагональныеСистемы() {}

    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор решить(Вектор lower, Вектор diag, Вектор upper, Вектор rhs) { int n=diag.size();if(lower.size()!=n||upper.size()!=n||rhs.size()!=n)throw new IllegalArgumentException();double[] d=diag.data(),b=rhs.data(),u=upper.data(),l=lower.data();for(int i=0;i<n;i++){if(!Double.isFinite(d[i])||!Double.isFinite(b[i])||!Double.isFinite(l[i])||!Double.isFinite(u[i]))throw new IllegalArgumentException();if(i>0){if(d[i-1]==0)throw new ArithmeticException("Нулевой ведущий элемент");double q=l[i]/d[i-1];d[i]-=q*u[i-1];b[i]-=q*b[i-1];}}for(int i=n-1;i>=0;i--){if(d[i]==0)throw new ArithmeticException("Нулевой ведущий элемент");b[i]=(b[i]-(i+1<n?u[i]*b[i+1]:0))/d[i];if(!Double.isFinite(b[i]))throw new ArithmeticException();}return new Вектор(b); }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор solve(Вектор lower, Вектор diag, Вектор upper, Вектор rhs) { return решить(lower, diag, upper, rhs); }
}
