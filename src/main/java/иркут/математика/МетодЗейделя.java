package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class МетодЗейделя {
    private МетодЗейделя() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор solve(Матрица a, Вектор b, double tol, int limit) { int n=b.size();if(a.rows()!=n||a.cols()!=n||!(tol>0&&Double.isFinite(tol))||limit<1)throw new IllegalArgumentException();double[] x=new double[n];for(int k=0;k<limit;k++){double[] y=x.clone();for(int i=0;i<n;i++){double s=b.get(i);for(int j=0;j<n;j++)if(j!=i)s-=a.get(i,j)*y[j];y[i]=s/a.get(i,i);if(!Double.isFinite(y[i]))throw new ArithmeticException();}double err=0;for(int i=0;i<n;i++){double s=-b.get(i);for(int j=0;j<n;j++)s+=a.get(i,j)*y[j];err=Math.max(err,Math.abs(s));}if(err<=tol)return new Вектор(y);x=y;}throw new ArithmeticException("Нет сходимости"); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор решить(Матрица a, Вектор b, double tol, int limit) { return solve(a, b, tol, limit); }
}
