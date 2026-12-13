package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class РасстояниеМахаланобиса {
    private РасстояниеМахаланобиса() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double расстояние(Вектор x, Вектор y, Матрица covariance) {
        int n=x.size();require(y.size()==n&&covariance.rows()==n&&covariance.cols()==n);finite(x.data());finite(y.data());Матрица l=РазложениеХолецкого.factor(covariance);double[] z=new double[n];double norm=0;for(int i=0;i<n;i++){double s=x.get(i)-y.get(i);for(int j=0;j<i;j++)s-=l.get(i,j)*z[j];z[i]=result(s/l.get(i,i));norm=Math.hypot(norm,z[i]);}return result(norm);
    }
    public static double distance(Вектор x, Вектор y, Матрица covariance) { return расстояние(x, y, covariance); }

}
