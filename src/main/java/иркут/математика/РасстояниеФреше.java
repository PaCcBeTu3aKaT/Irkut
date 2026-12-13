package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class РасстояниеФреше {
    private РасстояниеФреше() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double расстояние(Матрица a, Матрица b) {
        require(a.cols()==b.cols());finite(a.data());finite(b.data());double[] dp=new double[b.rows()];Arrays.fill(dp,Double.POSITIVE_INFINITY);for(int i=0;i<a.rows();i++){double diag=Double.POSITIVE_INFINITY;for(int j=0;j<b.rows();j++){double up=dp[j],d=0;for(int k=0;k<a.cols();k++)d=Math.hypot(d,a.get(i,k)-b.get(j,k));dp[j]=i==0&&j==0?d:Math.max(d,Math.min(up,Math.min(diag,j>0?dp[j-1]:Double.POSITIVE_INFINITY)));diag=up;}}return result(dp[b.rows()-1]);
    }
    public static double distance(Матрица a, Матрица b) { return расстояние(a, b); }

}
