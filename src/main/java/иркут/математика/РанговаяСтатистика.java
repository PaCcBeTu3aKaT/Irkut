package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class РанговаяСтатистика {
    private РанговаяСтатистика() {}
    private static void finite(Вектор v){for(double q:v.data())if(!Double.isFinite(q))throw new IllegalArgumentException();}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор ранги(Вектор x) {
        finite(x);int n=x.size();Integer[] ix=new Integer[n];Arrays.setAll(ix,i->i);Arrays.sort(ix,Comparator.comparingDouble(i->x.get(i)==0?0:x.get(i)));double[] out=new double[n];for(int i=0;i<n;){int j=i+1;while(j<n&&x.get(ix[j])==x.get(ix[i]))j++;double rank=(i+1.0+j)/2;for(int k=i;k<j;k++)out[ix[k]]=rank;i=j;}return new Вектор(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор ranks(Вектор x) { return ранги(x); }

    public static double спирмен(Вектор x, Вектор y) {
        if(x.size()!=y.size())throw new IllegalArgumentException();Вектор a=ранги(x),b=ранги(y);double m=(x.size()+1.0)/2,aa=0,bb=0,ab=0;for(int i=0;i<x.size();i++){double u=a.get(i)-m,v=b.get(i)-m;aa+=u*u;bb+=v*v;ab+=u*v;}if(aa==0||bb==0)throw new ArithmeticException("Постоянные ранги");return ab/Math.sqrt(aa)/Math.sqrt(bb);
    }
    public static double spearman(Вектор x, Вектор y) { return спирмен(x, y); }

    public static double кендалл(Вектор x, Вектор y) {
        finite(x);finite(y);if(x.size()!=y.size())throw new IllegalArgumentException();long c=0,d=0,tx=0,ty=0;for(int i=0;i<x.size();i++)for(int j=i+1;j<x.size();j++){int a=x.get(i)==x.get(j)?0:Double.compare(x.get(i),x.get(j)),b=y.get(i)==y.get(j)?0:Double.compare(y.get(i),y.get(j));if(a==0&&b==0)continue;if(a==0)tx++;else if(b==0)ty++;else if(a==b)c++;else d++;}double q=Math.sqrt((double)c+d+tx)*Math.sqrt((double)c+d+ty);if(q==0)throw new ArithmeticException("Неопределённая корреляция");return (c-d)/q;
    }
    public static double kendallTauB(Вектор x, Вектор y) { return кендалл(x, y); }
}
