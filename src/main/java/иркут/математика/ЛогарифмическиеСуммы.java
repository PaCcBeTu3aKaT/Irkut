package иркут.математика;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
public final class ЛогарифмическиеСуммы {
    private ЛогарифмическиеСуммы(){}
    public static double логсумэксп(Вектор x){double[] a=x.raw();double m=Double.NEGATIVE_INFINITY;int im=0;for(int i=0;i<a.length;i++){if(Double.isNaN(a[i]))throw new IllegalArgumentException();if(a[i]>m){m=a[i];im=i;}}if(!Double.isFinite(m))return m;double s=0,c=0;for(int i=0;i<a.length;i++)if(i!=im){double y=Math.exp(a[i]-m)-c,t=s+y;c=(t-s)-y;s=t;}return m+Math.log1p(s);}
    public static double logSumExp(Вектор x){return логсумэксп(x);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор нормировка(Вектор x){double[] a=x.data();Ядро.finite(a);double m=Double.NEGATIVE_INFINITY,s=0;for(double v:a)m=Math.max(m,v);for(int i=0;i<a.length;i++){a[i]=Math.exp(a[i]-m);s+=a[i];}for(int i=0;i<a.length;i++)a[i]/=s;return new Вектор(a,true);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор softmax(Вектор x){return нормировка(x);}
}
