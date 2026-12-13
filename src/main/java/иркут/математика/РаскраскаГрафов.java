package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class РаскраскаГрафов {
    private РаскраскаГрафов() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор color(Матрица adjacency) { int n=adjacency.rows();if(adjacency.cols()!=n)throw new IllegalArgumentException();int[] colors=new int[n],degree=new int[n];Arrays.fill(colors,-1);for(int i=0;i<n;i++)for(int j=0;j<n;j++){double a=adjacency.get(i,j);if((a!=0&&a!=1)||a!=adjacency.get(j,i)||i==j&&a!=0)throw new IllegalArgumentException();degree[i]+=(int)a;}for(int k=0;k<n;k++){int best=-1,score=-1;for(int i=0;i<n;i++)if(colors[i]<0){BitSet s=new BitSet();for(int j=0;j<n;j++)if(colors[j]>=0&&adjacency.get(i,j)!=0)s.set(colors[j]);if(s.cardinality()>score||s.cardinality()==score&&degree[i]>degree[best]){best=i;score=s.cardinality();}}BitSet s=new BitSet();for(int j=0;j<n;j++)if(colors[j]>=0&&adjacency.get(best,j)!=0)s.set(colors[j]);colors[best]=s.nextClearBit(0);}double[] out=new double[n];for(int i=0;i<n;i++)out[i]=colors[i];return new Вектор(out); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор раскрасить(Матрица adjacency) { return color(adjacency); }
}
