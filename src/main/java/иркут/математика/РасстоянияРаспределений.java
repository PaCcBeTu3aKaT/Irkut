package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class РасстоянияРаспределений {
    private РасстоянияРаспределений() {}
    private static double[] distances(Вектор x,Вектор y){double[] a=x.data(),b=y.data();Ядро.finite(a);Ядро.finite(b);Arrays.sort(a);Arrays.sort(b);int i=0,j=0;double prev=Math.min(a[0],b[0]),w=0,k=0;while(i<a.length||j<b.length){double next=Math.min(i<a.length?a[i]:Double.POSITIVE_INFINITY,j<b.length?b[j]:Double.POSITIVE_INFINITY),diff=Math.abs((double)i/a.length-(double)j/b.length);if(diff!=0){double span=next-prev;w+=Double.isFinite(span)?span*diff:next*diff-prev*diff;}while(i<a.length&&a[i]==next)i++;while(j<b.length&&b[j]==next)j++;k=Math.max(k,Math.abs((double)i/a.length-(double)j/b.length));prev=next;}return new double[]{w,k};}
    public static double вассерштейн1(Вектор x, Вектор y) { return distances(x,y)[0]; }
    public static double wasserstein1(Вектор x, Вектор y) { return вассерштейн1(x, y); }
    public static double колмогоров(Вектор x, Вектор y) { return distances(x,y)[1]; }
    public static double kolmogorov(Вектор x, Вектор y) { return колмогоров(x, y); }
}
