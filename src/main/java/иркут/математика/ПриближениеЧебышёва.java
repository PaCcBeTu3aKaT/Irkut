package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ПриближениеЧебышёва {

    private ПриближениеЧебышёва() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор коэффициенты(DoubleUnaryOperator f, double a, double b, int n) {
        if(n<1||!Double.isFinite(b-a)||!(a<b))throw new IllegalArgumentException("Интервал");double[] out=new double[n],values=new double[n];for(int j=0;j<n;j++){double t=Math.cos(Math.PI*(j+.5)/n);values[j]=f.applyAsDouble(.5*a+.5*b+.5*(b-a)*t);if(!Double.isFinite(values[j]))throw new ArithmeticException("Функция");}for(int k=0;k<n;k++){for(int j=0;j<n;j++)out[k]+=values[j]/n*Math.cos(Math.PI*k*(j+.5)/n);if(k>0)out[k]*=2;}return new Вектор(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор coefficients(DoubleUnaryOperator f, double a, double b, int n) { return коэффициенты(f, a, b, n); }
    public static double значение(Вектор c, double a, double b, double x) {
        if(!(a<b&&x>=a&&x<=b&&Double.isFinite(b-a)))throw new IllegalArgumentException("Интервал");double t=2*((x-a)/(b-a))-1,u=0,v=0;for(int k=c.size()-1;k>=1;k--){double z=2*t*u-v+c.get(k);v=u;u=z;}return t*u-v+c.get(0);
    }
    public static double evaluate(Вектор c, double a, double b, double x) { return значение(c, a, b, x); }
}
