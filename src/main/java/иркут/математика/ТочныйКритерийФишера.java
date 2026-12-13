package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ТочныйКритерийФишера {
    private ТочныйКритерийФишера() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double вероятность(int a, int b, int c, int d) {
        require(a>=0&&b>=0&&c>=0&&d>=0);int n=Math.addExact(Math.addExact(a,b),Math.addExact(c,d));require(n<=1000000);int r=a+b,k=a+c,lo=Math.max(0,r-(n-k)),hi=Math.min(r,k);int mode=(int)Math.max(lo,Math.min(hi,((long)(r+1)*(k+1))/(n+2L)));double obs=0;
        if(a<mode)for(int x=mode;x>a;x--)obs+=down(n,r,k,x);else for(int x=mode;x<a;x++)obs+=up(n,r,k,x);
        double total=1,tail=obs>=-1e-12?1:0,z=0;for(int x=mode;x>lo;x--){z+=down(n,r,k,x);double w=Math.exp(z);total+=w;if(z<=obs+1e-12)tail+=w;}z=0;for(int x=mode;x<hi;x++){z+=up(n,r,k,x);double w=Math.exp(z);total+=w;if(z<=obs+1e-12)tail+=w;}return Math.min(1,tail/total);
    }
    public static double pValue(int a, int b, int c, int d) { return вероятность(a, b, c, d); }
    private static double down(int n,int r,int k,int x){return Math.log((double)x*(n-k-r+x)/((double)(k-x+1)*(r-x+1)));}
    private static double up(int n,int r,int k,int x){return Math.log((double)(k-x)*(r-x)/((double)(x+1)*(n-k-r+x+1)));}
}
