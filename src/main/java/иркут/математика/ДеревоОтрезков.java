package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ДеревоОтрезков {
    private final int n,base;private final double[] tree;
    public ДеревоОтрезков(Вектор values){n=values.size();int b=1;while(b<n)b=Math.multiplyExact(b,2);base=b;tree=new double[Math.multiplyExact(2,b)];double[] a=values.data();Ядро.finite(a);System.arraycopy(a,0,tree,base,n);for(int k=base-1;k>0;k--)tree[k]=tree[2*k]+tree[2*k+1];}
    public int размер() { return n; }
    public int size() { return размер(); }
    public void установить(int index, double value) { Objects.checkIndex(index,n);Ядро.finite(value);int k=base+index;tree[k]=value;for(k/=2;k>0;k/=2)tree[k]=tree[2*k]+tree[2*k+1]; }
    public void set(int index, double value) { установить(index, value); }
    public double сумма(int begin, int end) { Objects.checkFromToIndex(begin,end,n);double l=0,r=0;for(int a=begin+base,b=end+base;a<b;a/=2,b/=2){if((a&1)!=0)l+=tree[a++];if((b&1)!=0)r=tree[--b]+r;}return l+r; }
    public double sum(int begin, int end) { return сумма(begin, end); }
}
