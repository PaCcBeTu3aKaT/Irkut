package иркут.математика;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
public final class ПроекцияНаСимплекс {
    private ПроекцияНаСимплекс(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор проекция(Вектор x, double mass){Ядро.require(mass>0&&Double.isFinite(mass));double[] a=x.data(),s=a.clone();Ядро.finite(a);Arrays.sort(s);double max=s[s.length-1],sum=0,theta=1;for(int k=1;k<=s.length;k++){double q=deficit(max,s[s.length-k],mass);if(q>=theta)break;sum+=q;theta=(1+sum)/k;}for(int i=0;i<a.length;i++)a[i]=mass*Math.max(0,theta-deficit(max,a[i],mass));return new Вектор(a,true);}
    private static double deficit(double max,double x,double mass){double d=max-x;return Double.isFinite(d)?d/mass:max/mass-x/mass;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор project(Вектор x, double mass){return проекция(x, mass);}
}
