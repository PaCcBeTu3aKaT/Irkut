package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class УстойчивыеПаросочетания {
    private УстойчивыеПаросочетания() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор сочетать(Матрица left, Матрица right) {
        int n=left.rows();require(left.cols()==n&&right.rows()==n&&right.cols()==n);int[][] rank=new int[n][n],pref=new int[n][n];for(int i=0;i<n;i++){boolean[] a=new boolean[n],b=new boolean[n];for(int j=0;j<n;j++){double x=left.get(i,j),y=right.get(i,j);require(x==(int)x&&y==(int)y&&x>=0&&x<n&&y>=0&&y<n&&!a[(int)x]&&!b[(int)y]);a[(int)x]=b[(int)y]=true;pref[i][j]=(int)x;rank[i][(int)y]=j;}}int[] mate=new int[n],next=new int[n];Arrays.fill(mate,-1);ArrayDeque<Integer> free=new ArrayDeque<>();for(int i=0;i<n;i++)free.add(i);while(!free.isEmpty()){int i=free.remove(),j=pref[i][next[i]++],k=mate[j];if(k<0||rank[j][i]<rank[j][k]){mate[j]=i;if(k>=0)free.add(k);}else free.add(i);}double[] out=new double[n];for(int j=0;j<n;j++)out[mate[j]]=j;return new Вектор(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор match(Матрица left, Матрица right) { return сочетать(left, right); }

}
