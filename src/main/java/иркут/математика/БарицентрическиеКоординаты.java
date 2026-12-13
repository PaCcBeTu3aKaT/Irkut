package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class БарицентрическиеКоординаты {
    private БарицентрическиеКоординаты() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор координаты(Матрица vertices, Вектор point) {
        int n=point.size();require(vertices.rows()==n+1&&vertices.cols()==n);finite(vertices.data());finite(point.data());double[] a=new double[Math.multiplyExact(n,n)],b=point.data();for(int i=0;i<n;i++){b[i]-=vertices.get(0,i);for(int j=0;j<n;j++)a[i*n+j]=vertices.get(j+1,i)-vertices.get(0,i);}double[] z=иркут.наука.внутреннее.Ядро.gaussFlat(a,b,n),out=new double[n+1];out[0]=1;for(int i=0;i<n;i++){out[i+1]=z[i];out[0]-=z[i];}return new Вектор(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор coordinates(Матрица vertices, Вектор point) { return координаты(vertices, point); }

}
