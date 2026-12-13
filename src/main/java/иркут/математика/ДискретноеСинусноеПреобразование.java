package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class ДискретноеСинусноеПреобразование {
    private ДискретноеСинусноеПреобразование() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор transform(Вектор x) { int n=x.size(); double[] y=new double[n]; double f=Math.sqrt(2.0/(n+1.0)); for(int k=0;k<n;k++)for(int j=0;j<n;j++)y[k]+=f*x.get(j)*Math.sin(Math.PI*(j+1.0)*(k+1)/(n+1.0)); return new Вектор(y); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор преобразовать(Вектор x) { return transform(x); }
}
