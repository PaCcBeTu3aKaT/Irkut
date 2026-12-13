package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ВенгерскийАлгоритм {
    private ВенгерскийАлгоритм() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор назначение(Матрица cost) {
        int n=cost.rows(),m=cost.cols();require(n<=m);finite(cost.data());double[] u=new double[n+1],v=new double[m+1],d=new double[m+1];int[] p=new int[m+1],way=new int[m+1];boolean[] used=new boolean[m+1];for(int i=1;i<=n;i++){иркут.наука.внутреннее.Ядро.cancel();p[0]=i;int j0=0;Arrays.fill(d,Double.POSITIVE_INFINITY);Arrays.fill(used,false);do{used[j0]=true;int i0=p[j0],j1=0;double delta=Double.POSITIVE_INFINITY;for(int j=1;j<=m;j++)if(!used[j]){double x=result(cost.get(i0-1,j-1)-u[i0]-v[j]);if(x<d[j]){d[j]=x;way[j]=j0;}if(d[j]<delta){delta=d[j];j1=j;}}for(int j=0;j<=m;j++){if(used[j]){u[p[j]]=result(u[p[j]]+delta);v[j]=result(v[j]-delta);}else d[j]-=delta;}j0=j1;}while(p[j0]!=0);do{int j=way[j0];p[j0]=p[j];j0=j;}while(j0!=0);}double[] x=new double[n];for(int j=1;j<=m;j++)if(p[j]>0)x[p[j]-1]=j-1;return new Вектор(x);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор assignment(Матрица cost) { return назначение(cost); }

}
