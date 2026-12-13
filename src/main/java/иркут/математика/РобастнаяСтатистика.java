package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class РобастнаяСтатистика {
    private РобастнаяСтатистика() {}
    private static double[] sorted(Вектор x){double[] a=x.data();for(double q:a)if(!Double.isFinite(q))throw new IllegalArgumentException();Arrays.sort(a);return a;}
    private static double med(double[] a){int n=a.length;return n%2==1?a[n/2]:.5*a[n/2-1]+.5*a[n/2];}

    public static double медиана(Вектор x) {
        return med(sorted(x));
    }
    public static double median(Вектор x) { return медиана(x); }

    public static double мад(Вектор x) {
        double[] a=sorted(x);double m=med(a);for(int i=0;i<a.length;i++)a[i]=Math.abs(a[i]-m);Arrays.sort(a);double result=med(a);if(!Double.isFinite(result))throw new ArithmeticException("Диапазон MAD");return result;
    }
    public static double mad(Вектор x) { return мад(x); }

    public static double хьюбер(Вектор x, double threshold, double tol, int maxIterations) {
        double[] a=sorted(x);if(!(threshold>0&&Double.isFinite(threshold)&&tol>0&&Double.isFinite(tol))||maxIterations<1)throw new IllegalArgumentException();double l=a[0],r=a[a.length-1];for(int k=0;k<maxIterations;k++){double m=.5*l+.5*r,s=0;for(double v:a)s+=Math.max(-1,Math.min(1,(v-m)/threshold));if(s==0||r-l<=tol||m==l||m==r)return m;if(s>0)l=m;else r=m;}throw new ArithmeticException("Нет сходимости");
    }
    public static double huberLocation(Вектор x, double threshold, double tol, int maxIterations) { return хьюбер(x, threshold, tol, maxIterations); }

    public static double тейл_сен(Вектор x, Вектор y) {
        if(x.size()!=y.size()||x.size()<2)throw new IllegalArgumentException();int n=x.size(),k=0;double[] slopes=new double[Math.toIntExact((long)n*(n-1)/2)];for(int i=0;i<n;i++)for(int j=i+1;j<n;j++)if(x.get(i)!=x.get(j)){double z=(y.get(j)-y.get(i))/(x.get(j)-x.get(i));if(!Double.isFinite(z))throw new IllegalArgumentException();slopes[k++]=z;}if(k==0)throw new IllegalArgumentException("Совпавшие x");slopes=Arrays.copyOf(slopes,k);Arrays.sort(slopes);return med(slopes);
    }
    public static double theilSen(Вектор x, Вектор y) { return тейл_сен(x, y); }
}
