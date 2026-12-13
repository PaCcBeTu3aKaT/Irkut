package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ПерсистентныеГомологии {
    private ПерсистентныеГомологии() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор смерти(Матрица points) {
        int n=points.rows();require(n>=2);finite(points.data());int count=Math.multiplyExact(n,n-1)/2;double[][] e=new double[count][3];int k=0;for(int i=0;i<n;i++)for(int j=0;j<i;j++){double d=0;for(int q=0;q<points.cols();q++)d=Math.hypot(d,points.get(i,q)-points.get(j,q));e[k++]=new double[]{result(d),i,j};}Arrays.sort(e,Comparator.comparingDouble(a->a[0]));int[] parent=new int[n];for(int i=0;i<n;i++)parent[i]=i;double[] out=new double[n-1];k=0;for(double[] a:e){int i=find(parent,(int)a[1]),j=find(parent,(int)a[2]);if(i!=j){parent[i]=j;out[k++]=a[0];if(k==n-1)break;}}return new Вектор(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор deaths(Матрица points) { return смерти(points); }
    private static int find(int[] p,int i){while(i!=p[i]){p[i]=p[p[i]];i=p[i];}return i;}
}
