package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ПреобразованиеХартли {
    private ПреобразованиеХартли() {}
    private static void require(boolean ok){иркут.наука.внутреннее.Ядро.require(ok);}
    private static void finite(double... a){иркут.наука.внутреннее.Ядро.finite(a);}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор преобразовать(Вектор signal, boolean inverse) { int n=signal.size();double[] x=signal.data(),y=new double[n];finite(x);if((n&(n-1))==0){double[] z=new double[2*n];for(int i=0;i<n;i++)z[2*i]=x[i];Матрица m=БыстроеФурье.преобразовать(new Матрица(n,2,z),false);for(int i=0;i<n;i++)y[i]=m.get(i,0)-m.get(i,1);}else for(int k=0;k<n;k++)for(int j=0;j<n;j++){double a=2*Math.PI*((long)k*j%n)/n;y[k]+=x[j]*(Math.cos(a)+Math.sin(a));}if(inverse)for(int i=0;i<n;i++)y[i]/=n;finite(y);return new Вектор(y); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор transform(Вектор signal, boolean inverse) { return преобразовать(signal, inverse); }
}
