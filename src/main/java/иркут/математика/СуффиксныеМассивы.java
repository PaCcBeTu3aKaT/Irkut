package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class СуффиксныеМассивы {
    private СуффиксныеМассивы() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор build(String text) { int[] a=text.codePoints().toArray();int n=a.length;if(n==0)throw new IllegalArgumentException();Integer[] ix=new Integer[n];int[] rank=a.clone();for(int i=0;i<n;i++)ix[i]=i;for(int k=1;k<n;k=k>n/2?n:2*k){final int[] r=rank;final int h=k;Comparator<Integer> cmp=Comparator.comparingInt((Integer i)->r[i]).thenComparingInt(i->i+h<n?r[i+h]:-1);Arrays.sort(ix,cmp);rank=new int[n];for(int i=1;i<n;i++)rank[ix[i]]=rank[ix[i-1]]+(cmp.compare(ix[i-1],ix[i])==0?0:1);if(rank[ix[n-1]]==n-1)break;}double[] out=new double[n];for(int i=0;i<n;i++)out[i]=ix[i];return new Вектор(out); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор построить(String text) { return build(text); }
}
