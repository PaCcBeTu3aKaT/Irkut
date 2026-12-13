package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class АлгоритмФлойдаУоршелла {
    private АлгоритмФлойдаУоршелла() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица расстояния(Матрица a) {
        int n=a.rows();require(a.cols()==n);double[] d=a.data();for(int i=0;i<d.length;i++)require(!Double.isNaN(d[i])&&d[i]!=Double.NEGATIVE_INFINITY);for(int i=0;i<n;i++)d[i*n+i]=Math.min(0,d[i*n+i]);for(int k=0;k<n;k++){иркут.наука.внутреннее.Ядро.cancel();for(int i=0;i<n;i++)if(Double.isFinite(d[i*n+k]))for(int j=0;j<n;j++)if(Double.isFinite(d[k*n+j]))d[i*n+j]=Math.min(d[i*n+j],result(d[i*n+k]+d[k*n+j]));}for(int i=0;i<n;i++)if(d[i*n+i]<0)throw new ArithmeticException("Отрицательный цикл");return new Матрица(n,n,d);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица distances(Матрица a) { return расстояния(a); }

}
