package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ЭкстраполяцияРичардсона {
    private ЭкстраполяцияРичардсона() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор оценить(Вектор approximations, double ratio, int order, int increment) { Ядро.finite(ratio);Ядро.require(ratio>1&&order>0&&increment>0&&approximations.size()>=2);double[] q=approximations.data();Ядро.finite(q);double previous=q[q.length-1];for(int k=1;k<q.length;k++){double power=Math.pow(ratio,(double)order+(double)(k-1)*increment);double denom=power-1;if(!(denom>0))throw new ArithmeticException("Порядок");previous=q[q.length-1];for(int i=q.length-1;i>=k;i--)q[i]+=(q[i]-q[i-1])/denom;}double x=q[q.length-1];Ядро.finite(x,previous);return new Вектор(new double[]{x,Math.abs(x-previous)}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор estimate(Вектор approximations, double ratio, int order, int increment) { return оценить(approximations, ratio, order, increment); }
}
