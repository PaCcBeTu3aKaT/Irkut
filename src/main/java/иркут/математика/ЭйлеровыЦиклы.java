package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class ЭйлеровыЦиклы {
    private ЭйлеровыЦиклы() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор cycle(Матрица adjacency) { int n=adjacency.rows();if(adjacency.cols()!=n)throw new IllegalArgumentException();int[][] a=new int[n][n];int start=0,edges=0;for(int i=0;i<n;i++){long d=0;for(int j=0;j<n;j++){double q=adjacency.get(i,j);if(q<0||q>Integer.MAX_VALUE||q!=(int)q||q!=adjacency.get(j,i)||i==j&&q!=0)throw new IllegalArgumentException();a[i][j]=(int)q;d+=a[i][j];if(j<i)edges=Math.addExact(edges,a[i][j]);}if(d%2!=0)throw new IllegalArgumentException("Нечётная степень");if(d>0)start=i;}int[] stack=new int[Math.addExact(edges,1)],next=new int[n];double[] out=new double[stack.length];int top=0,k=0;stack[0]=start;while(top>=0){int i=stack[top];while(next[i]<n&&a[i][next[i]]==0)next[i]++;if(next[i]==n)out[k++]=stack[top--];else{int j=next[i];a[i][j]--;a[j][i]--;stack[++top]=j;}}if(k!=out.length)throw new IllegalArgumentException("Несвязный граф");return new Вектор(out); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор цикл(Матрица adjacency) { return cycle(adjacency); }
}
