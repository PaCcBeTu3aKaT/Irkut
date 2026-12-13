package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class КорреляцияКендалла {
    private КорреляцияКендалла() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double тау(Вектор a, Вектор b) {
        int n=a.size();require(n>=2&&b.size()==n);double[] x=a.data(),y=b.data();finite(x);finite(y);long c=0,d=0,tx=0,ty=0;for(int i=0;i<n;i++)for(int j=0;j<i;j++){int u=x[i]==x[j]?0:x[i]>x[j]?1:-1,v=y[i]==y[j]?0:y[i]>y[j]?1:-1;if(u==0&&v==0)continue;if(u==0)tx++;else if(v==0)ty++;else if(u==v)c++;else d++;}double den=Math.sqrt((double)(c+d+tx)*(c+d+ty));require(den>0);return (c-d)/den;
    }
    public static double tau(Вектор a, Вектор b) { return тау(a, b); }

}
