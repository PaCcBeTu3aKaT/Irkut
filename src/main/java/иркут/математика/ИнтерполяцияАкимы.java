package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ИнтерполяцияАкимы {
    private ИнтерполяцияАкимы() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double интерполировать(Вектор x, Вектор y, double t) {
        int n=x.size();require(n>=5&&y.size()==n);double[] a=x.data(),b=y.data(),s=new double[n+3],d=new double[n];finite(a);finite(b);finite(t);require(t>=a[0]&&t<=a[n-1]);for(int i=0;i<n-1;i++){require(a[i+1]>a[i]);s[i+2]=result((b[i+1]-b[i])/(a[i+1]-a[i]));}s[1]=2*s[2]-s[3];s[0]=2*s[1]-s[2];s[n+1]=2*s[n]-s[n-1];s[n+2]=2*s[n+1]-s[n];for(int i=0;i<n;i++){double w=Math.abs(s[i+3]-s[i+2]),q=Math.abs(s[i+1]-s[i]);d[i]=result(w+q==0?(s[i+1]+s[i+2])*.5:(w*s[i+1]+q*s[i+2])/(w+q));}int k=Arrays.binarySearch(a,t);if(k>=0)return b[k];k=-k-2;double h=a[k+1]-a[k],u=(t-a[k])/h,z=1-u;return result(z*z*(1+2*u)*b[k]+u*u*(3-2*u)*b[k+1]+h*u*z*(z*d[k]-u*d[k+1]));
    }
    public static double interpolate(Вектор x, Вектор y, double t) { return интерполировать(x, y, t); }

}
