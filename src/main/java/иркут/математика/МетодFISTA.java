package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class МетодFISTA {
    private МетодFISTA() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор лассо(Матрица a, Вектор b, double lambda, double tol, int limit) {
        int m=a.rows(),n=a.cols();require(b.size()==m&&lambda>=0&&tol>0&&limit>0);finite(lambda,tol);double[] aa=a.data(),bb=b.data(),x=new double[n],z=x.clone(),next=x.clone(),r=new double[m],g=new double[n];finite(aa);finite(bb);double L=0;for(double v:aa)L+=v*v;require(Double.isFinite(L)&&L>0);double t=1;for(int k=0;k<limit;k++){иркут.наука.внутреннее.Ядро.cancel();grad(aa,bb,z,r,g,m,n);for(int j=0;j<n;j++){double u=z[j]-g[j]/L;next[j]=result(Math.copySign(Math.max(0,Math.abs(u)-lambda/L),u));}grad(aa,bb,next,r,g,m,n);double err=0;for(int j=0;j<n;j++)err=Math.max(err,next[j]==0?Math.max(0,Math.abs(g[j])-lambda):Math.abs(g[j]+Math.copySign(lambda,next[j])));if(err<=tol)return new Вектор(next);double nt=(1+Math.sqrt(1+4*t*t))/2;for(int j=0;j<n;j++)z[j]=next[j]+(t-1)/nt*(next[j]-x[j]);double[] swap=x;x=next;next=swap;t=nt;}throw new ArithmeticException("FISTA не сошёлся");
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор lasso(Матрица a, Вектор b, double lambda, double tol, int limit) { return лассо(a, b, lambda, tol, limit); }
    private static void grad(double[] a,double[] b,double[] x,double[] r,double[] g,int m,int n){Arrays.fill(g,0);for(int i=0;i<m;i++){double s=-b[i];for(int j=0;j<n;j++)s+=a[i*n+j]*x[j];r[i]=result(s);for(int j=0;j<n;j++)g[j]+=a[i*n+j]*s;}finite(g);}
}
