package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ПуассонБиномиальноеРаспределение {
    private ПуассонБиномиальноеРаспределение() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор вероятности(Вектор p) { double[] q=new double[Math.addExact(p.size(),1)];q[0]=1;for(int i=0;i<p.size();i++){Ядро.cancel();double x=p.get(i);Ядро.require(x>=0&&x<=1);for(int k=i+1;k>0;k--)q[k]=q[k]*(1-x)+q[k-1]*x;q[0]*=1-x;}return new Вектор(q); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор probabilities(Вектор p) { return вероятности(p); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор моменты(Вектор p) { double mean=0,var=0;for(double x:p.data()){Ядро.require(x>=0&&x<=1);mean+=x;var+=x*(1-x);}return new Вектор(new double[]{mean,var}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор moments(Вектор p) { return моменты(p); }
}
