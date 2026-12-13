package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class УравнениеПуассонаБольцмана {
    private УравнениеПуассонаБольцмана() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор solve(int n, double dx, double kappa, double left, double right, double tol, int limit) { if(n<3||!(dx>0&&kappa>=0&&tol>0&&Double.isFinite(dx+kappa+tol))||limit<1||!Double.isFinite(left+right))throw new IllegalArgumentException();double[] x=new double[n];for(int i=0;i<n;i++)x[i]=left+(right-left)*i/(n-1);double k=kappa*dx;k*=k;for(int it=0;it<limit;it++){double[] diag=new double[n-2],rhs=new double[n-2];double err=0;for(int i=1;i<n-1;i++){double f=2*x[i]-x[i-1]-x[i+1]+k*Math.sinh(x[i]);diag[i-1]=2+k*Math.cosh(x[i]);rhs[i-1]=-f;err=Math.max(err,Math.abs(f));}if(err<=tol)return new Вектор(x);for(int i=1;i<diag.length;i++){rhs[i]+=rhs[i-1]/diag[i-1];diag[i]-=1/diag[i-1];}for(int i=diag.length-1;i>=0;i--)rhs[i]=(rhs[i]+(i+1<diag.length?rhs[i+1]:0))/diag[i];boolean ok=false;for(double a=1;a>=1e-8;a*=.5){double[] y=x.clone();for(int i=1;i<n-1;i++)y[i]+=a*rhs[i-1];double e=0;for(int i=1;i<n-1;i++)e=Math.max(e,Math.abs(2*y[i]-y[i-1]-y[i+1]+k*Math.sinh(y[i])));if(e<err){x=y;ok=true;break;}}if(!ok)throw new ArithmeticException();}throw new ArithmeticException("Нет сходимости"); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор решить(int n, double dx, double kappa, double left, double right, double tol, int limit) { return solve(n, dx, kappa, left, right, tol, limit); }
}
