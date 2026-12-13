package иркут.математика;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
public final class МедианнаяФильтрация {
    private МедианнаяФильтрация(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор фильтр(Вектор x, int radius){Ядро.require(radius>=0&&radius<x.size());double[] a=x.data(),b=new double[a.length];Ядро.finite(a);for(int i=0;i<a.length;i++){double[] w=Arrays.copyOfRange(a,Math.max(0,i-radius),(int)Math.min(a.length,(long)i+radius+1));Arrays.sort(w);b[i]=.5*w[(w.length-1)/2]+.5*w[w.length/2];}return new Вектор(b);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор filter(Вектор x, int radius){return фильтр(x, radius);}
}
