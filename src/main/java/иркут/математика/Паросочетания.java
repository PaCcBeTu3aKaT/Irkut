package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class Паросочетания {

    private Паросочетания() {}
    private static boolean augment(Матрица a,int i,int[] match,boolean[] seen){for(int j=0;j<match.length;j++)if(a.get(i,j)==1&&!seen[j]){seen[j]=true;if(match[j]<0||augment(a,match[j],match,seen)){match[j]=i;return true;}}return false;}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор двудольное(Матрица edges) {
        int m=edges.rows(),n=edges.cols();for(double x:edges.data())if(x!=0&&x!=1)throw new IllegalArgumentException("Матрица смежности");int[] match=new int[n];Arrays.fill(match,-1);for(int i=0;i<m;i++)augment(edges,i,match,new boolean[n]);double[] out=new double[m];Arrays.fill(out,-1);for(int j=0;j<n;j++)if(match[j]>=0)out[match[j]]=j;return new Вектор(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор bipartite(Матрица edges) { return двудольное(edges); }
}
