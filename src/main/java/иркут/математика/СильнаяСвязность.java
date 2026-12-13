package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class СильнаяСвязность {
    private СильнаяСвязность() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор компоненты(int n, Матрица edges) {
        if(n<1||edges.cols()!=2)throw new IllegalArgumentException();var a=new ArrayList<ArrayList<Integer>>();var b=new ArrayList<ArrayList<Integer>>();for(int i=0;i<n;i++){a.add(new ArrayList<>());b.add(new ArrayList<>());}for(int k=0;k<edges.rows();k++){double x=edges.get(k,0),y=edges.get(k,1);if(x!=Math.rint(x)||y!=Math.rint(y)||x<0||y<0||x>=n||y>=n)throw new IllegalArgumentException();a.get((int)x).add((int)y);b.get((int)y).add((int)x);}boolean[] seen=new boolean[n];int[] order=new int[n],next=new int[n],stack=new int[n];int count=0;for(int r=0;r<n;r++)if(!seen[r]){int top=0;stack[0]=r;seen[r]=true;while(top>=0){int i=stack[top];if(next[i]<a.get(i).size()){int j=a.get(i).get(next[i]++);if(!seen[j]){seen[j]=true;stack[++top]=j;}}else{order[count++]=i;top--;}}}double[] id=new double[n];Arrays.fill(id,-1);int c=0;for(int k=n-1;k>=0;k--){int r=order[k];if(id[r]>=0)continue;int top=0;stack[0]=r;id[r]=c;while(top>=0){for(int j:b.get(stack[top--]))if(id[j]<0){id[j]=c;stack[++top]=j;}}c++;}return new Вектор(id);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор components(int n, Матрица edges) { return компоненты(n, edges); }
}
