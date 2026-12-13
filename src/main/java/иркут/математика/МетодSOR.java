package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class МетодSOR {
    private МетодSOR() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор решить(Матрица a, Вектор b, double omega, double tol, int limit) {
        int n=b.size();require(a.rows()==n&&a.cols()==n&&omega>0&&omega<2&&tol>0&&limit>0);finite(omega,tol);double[] q=a.data(),rhs=b.data(),x=new double[n];finite(q);finite(rhs);for(int i=0;i<n;i++)require(q[i*n+i]!=0);for(int k=0;k<limit;k++){иркут.наука.внутреннее.Ядро.cancel();for(int i=0;i<n;i++){double s=rhs[i];for(int j=0;j<n;j++)if(j!=i)s-=q[i*n+j]*x[j];x[i]=result(x[i]+omega*(s/q[i*n+i]-x[i]));}double err=0;for(int i=0;i<n;i++){double s=-rhs[i];for(int j=0;j<n;j++)s+=q[i*n+j]*x[j];err=Math.max(err,Math.abs(result(s)));}if(err<=tol)return new Вектор(x);}throw new ArithmeticException("SOR не сошёлся");
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор solve(Матрица a, Вектор b, double omega, double tol, int limit) { return решить(a, b, omega, tol, limit); }

}
