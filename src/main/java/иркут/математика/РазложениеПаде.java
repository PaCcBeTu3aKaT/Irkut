package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class РазложениеПаде {
    private РазложениеПаде() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица аппроксимировать(Вектор series, int m, int n) {
        require(m>=0&&n>=1&&(long)m+n<series.size());double[] c=series.data();finite(c);double[] a=new double[Math.multiplyExact(n,n)],b=new double[n];for(int i=0;i<n;i++){int k=m+1+i;b[i]=-c[k];for(int j=0;j<n;j++)a[i*n+j]=k-j-1>=0?c[k-j-1]:0;}double[] z=иркут.наука.внутреннее.Ядро.gaussFlat(a,b,n);int w=Math.max(m,n)+1;double[] out=new double[Math.multiplyExact(2,w)];out[w]=1;System.arraycopy(z,0,out,w+1,n);for(int i=0;i<=m;i++){double q=c[i];for(int j=1;j<=Math.min(i,n);j++)q+=z[j-1]*c[i-j];out[i]=result(q);}return new Матрица(2,w,out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица approximate(Вектор series, int m, int n) { return аппроксимировать(series, m, n); }

}
