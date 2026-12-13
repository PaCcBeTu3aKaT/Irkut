package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class МетодПрогонкиЦиклический {
    private МетодПрогонкиЦиклический() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор решить(Вектор lower, Вектор diagonal, Вектор upper, double topRight, double bottomLeft, Вектор rhs) {
        int n=diagonal.size();require(n>=3&&lower.size()==n-1&&upper.size()==n-1&&rhs.size()==n);double[] l=lower.data(),d=diagonal.data(),u=upper.data(),b=rhs.data();finite(l);finite(d);finite(u);finite(b);finite(topRight,bottomLeft);double gamma=d[0]==0?-1:-d[0];d[0]-=gamma;d[n-1]-=bottomLeft*(topRight/gamma);double[] x=tri(l,d,u,b),v=new double[n];v[0]=gamma;v[n-1]=bottomLeft;v=tri(l,d,u,v);double den=1+v[0]+topRight/gamma*v[n-1];if(den==0)throw new ArithmeticException("Вырождение");double q=(x[0]+topRight/gamma*x[n-1])/den;for(int i=0;i<n;i++)x[i]=result(x[i]-q*v[i]);return new Вектор(x);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор solve(Вектор lower, Вектор diagonal, Вектор upper, double topRight, double bottomLeft, Вектор rhs) { return решить(lower, diagonal, upper, topRight, bottomLeft, rhs); }
    private static double[] tri(double[] l,double[] d,double[] u,double[] b){double[] a=d.clone(),x=b.clone();for(int i=1;i<a.length;i++){if(a[i-1]==0)throw new ArithmeticException("Нулевой ведущий элемент");double q=l[i-1]/a[i-1];a[i]=result(a[i]-q*u[i-1]);x[i]=result(x[i]-q*x[i-1]);}for(int i=a.length-1;i>=0;i--){if(a[i]==0)throw new ArithmeticException("Нулевой ведущий элемент");x[i]=result((x[i]-(i+1<a.length?u[i]*x[i+1]:0))/a[i]);}return x;}
}
