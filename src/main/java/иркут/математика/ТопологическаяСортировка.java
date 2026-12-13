package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ТопологическаяСортировка {
    private ТопологическаяСортировка() {}
    private static void require(boolean ok){иркут.наука.внутреннее.Ядро.require(ok);}
    private static void finite(double... a){иркут.наука.внутреннее.Ядро.finite(a);}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор порядок(Матрица adjacency) { int n=adjacency.rows();require(n==adjacency.cols());int[] degree=new int[n];for(int i=0;i<n;i++)for(int j=0;j<n;j++){finite(adjacency.get(i,j));if(adjacency.get(i,j)!=0)degree[j]++;}PriorityQueue<Integer> q=new PriorityQueue<>();for(int i=0;i<n;i++)if(degree[i]==0)q.add(i);double[] result=new double[n];int k=0;while(!q.isEmpty()){int i=q.remove();result[k++]=i;for(int j=0;j<n;j++)if(adjacency.get(i,j)!=0&&--degree[j]==0)q.add(j);}if(k!=n)throw new ArithmeticException("Цикл");return new Вектор(result); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор order(Матрица adjacency) { return порядок(adjacency); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор длины_путей(Матрица adjacency, int source) { int n=adjacency.rows();require(source>=0&&source<n);Вектор o=order(adjacency);double[] d=new double[n];Arrays.fill(d,Double.NEGATIVE_INFINITY);d[source]=0;for(double v:o.data()){int i=(int)v;if(d[i]==Double.NEGATIVE_INFINITY)continue;for(int j=0;j<n;j++)if(adjacency.get(i,j)!=0)d[j]=Math.max(d[j],d[i]+adjacency.get(i,j));}return new Вектор(d); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор longestPaths(Матрица adjacency, int source) { return длины_путей(adjacency, source); }
}
