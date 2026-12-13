package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class БарицентрическаяИнтерполяция {
    private БарицентрическаяИнтерполяция() {}


    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор веса(Вектор x) {
        int n=x.size();double[] log=new double[n],sign=new double[n];double max=Double.NEGATIVE_INFINITY;for(int i=0;i<n;i++){if(!Double.isFinite(x.get(i)))throw new IllegalArgumentException();sign[i]=1;for(int j=0;j<n;j++)if(i!=j){double d=x.get(i)-x.get(j);if(d==0||!Double.isFinite(d))throw new IllegalArgumentException("Узлы");log[i]-=Math.log(Math.abs(d));sign[i]*=Math.signum(d);}max=Math.max(max,log[i]);}for(int i=0;i<n;i++){log[i]=sign[i]*Math.exp(log[i]-max);if(log[i]==0)throw new ArithmeticException("Диапазон весов");}return new Вектор(log);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор weights(Вектор x) { return веса(x); }

    public static double значение(Вектор x, Вектор y, Вектор weights, double at) {
        if(x.size()!=y.size()||x.size()!=weights.size()||!Double.isFinite(at))throw new IllegalArgumentException();for(int i=0;i<x.size();i++)if(!Double.isFinite(x.get(i))||!Double.isFinite(y.get(i))||!Double.isFinite(weights.get(i))||weights.get(i)==0)throw new IllegalArgumentException("Узлы, значения и веса");double dist=Double.POSITIVE_INFINITY;for(int i=0;i<x.size();i++){double d=Math.abs(at-x.get(i));if(d==0)return y.get(i);dist=Math.min(dist,d);}double num=0,den=0;for(int i=0;i<x.size();i++){double w=weights.get(i)*(dist/(at-x.get(i)));num=Math.fma(w,y.get(i),num);den+=w;}double r=num/den;if(!Double.isFinite(r))throw new ArithmeticException("Интерполяция");return r;
    }
    public static double evaluate(Вектор x, Вектор y, Вектор weights, double at) { return значение(x, y, weights, at); }
}
