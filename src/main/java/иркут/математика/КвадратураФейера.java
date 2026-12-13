package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class КвадратураФейера {
    private КвадратураФейера() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица узлы(int n) {
        require(n>=1);double[] out=new double[Math.multiplyExact(n,2)];for(int i=0;i<n;i++){double t=Math.PI*(i+.5)/n,w=1;for(int k=1;k<=n/2;k++)w-=2*Math.cos(2*k*t)/(4.0*k*k-1);out[2*i]=Math.cos(t);out[2*i+1]=2*w/n;}return new Матрица(n,2,out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица nodes(int n) { return узлы(n); }
    public static double интеграл(DoubleUnaryOperator f, double a, double b, int n) {
        finite(a,b);require(a<=b);Матрица q=nodes(n);double h=b*.5-a*.5,mid=a*.5+b*.5,s=0;for(int i=0;i<n;i++)s+=q.get(i,1)*result(f.applyAsDouble(mid+h*q.get(i,0)));return result(h*s);
    }
    public static double integrate(DoubleUnaryOperator f, double a, double b, int n) { return интеграл(f, a, b, n); }

}
