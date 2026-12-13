package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class МинимальныеОстовы {
    private МинимальныеОстовы() {}
    private static int root(int[] p,int i){while(i!=p[i]){p[i]=p[p[i]];i=p[i];}return i;}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор краскал(int vertices, Матрица edges) {
        if(vertices<2||edges.cols()!=3)throw new IllegalArgumentException();Integer[] ix=new Integer[edges.rows()];Arrays.setAll(ix,i->i);for(int i:ix){double u=edges.get(i,0),v=edges.get(i,1),w=edges.get(i,2);if(!(u>=0&&u<vertices&&u==Math.rint(u)&&v>=0&&v<vertices&&v==Math.rint(v)&&Double.isFinite(w)))throw new IllegalArgumentException();}Arrays.sort(ix,Comparator.comparingDouble(i->edges.get(i,2)));int[] p=new int[vertices],size=new int[vertices];Arrays.setAll(p,i->i);Arrays.fill(size,1);double[] result=new double[vertices-1];int k=0;for(int e:ix){int u=root(p,(int)edges.get(e,0)),v=root(p,(int)edges.get(e,1));if(u==v)continue;if(size[u]<size[v]){int t=u;u=v;v=t;}p[v]=u;size[u]+=size[v];result[k++]=e;if(k==vertices-1)return new Вектор(result);}throw new IllegalArgumentException("Несвязный граф");
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор kruskal(int vertices, Матрица edges) { return краскал(vertices, edges); }

    public static double вес(int vertices, Матрица edges) {
        double sum=0;for(double i:краскал(vertices,edges).data())sum+=edges.get((int)i,2);if(!Double.isFinite(sum))throw new ArithmeticException();return sum;
    }
    public static double weight(int vertices, Матрица edges) { return вес(vertices, edges); }
}
