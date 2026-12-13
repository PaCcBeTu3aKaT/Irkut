package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class МонотонныеСплайны {
    private МонотонныеСплайны() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double интерполировать(Вектор x, Вектор y, double t) {
        int n=x.size();require(n>=2&&y.size()==n);finite(t);double[] a=x.data(),b=y.data(),h=new double[n-1],s=new double[n-1],d=new double[n];finite(a);finite(b);require(t>=a[0]&&t<=a[n-1]);for(int i=0;i<n-1;i++){h[i]=result(a[i+1]-a[i]);require(h[i]>0);s[i]=result((b[i+1]-b[i])/h[i]);}if(n==2)d[0]=d[1]=s[0];else{d[0]=end(h[0],h[1],s[0],s[1]);d[n-1]=end(h[n-2],h[n-3],s[n-2],s[n-3]);for(int i=1;i<n-1;i++)if(s[i-1]!=0&&s[i]!=0&&Math.copySign(1,s[i-1])==Math.copySign(1,s[i])){double scale=Math.max(h[i],h[i-1]),a1=h[i]/scale,a2=h[i-1]/scale,w=(2*a1+a2)/(3*(a1+a2));d[i]=1/(w/s[i-1]+(1-w)/s[i]);}}int k=Arrays.binarySearch(a,t);if(k>=0)return b[k];k=-k-2;double u=(t-a[k])/h[k],z=1-u;return result(z*z*(1+2*u)*b[k]+u*u*(3-2*u)*b[k+1]+h[k]*u*z*(z*d[k]-u*d[k+1]));
    }
    public static double interpolate(Вектор x, Вектор y, double t) { return интерполировать(x, y, t); }
    private static double end(double h,double k,double s,double t){double d=((2*h+k)*s-h*t)/(h+k);if(Math.signum(d)!=Math.signum(s))return 0;if(Math.signum(s)!=Math.signum(t)&&Math.abs(d)>3*Math.abs(s))return 3*s;return result(d);}
}
