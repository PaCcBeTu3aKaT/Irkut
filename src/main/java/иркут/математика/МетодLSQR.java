package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class МетодLSQR {
    private МетодLSQR() {}
    private static double norm(double[] x){double s=иркут.наука.внутреннее.Ядро.norm(x);return s;}
    private static void scale(double[] x,double s){for(int i=0;i<x.length;i++)x[i]*=s;}
    private static double[] ax(int[] p,int[] c,double[] a,double[] x,int m){double[] y=new double[m];for(int i=0;i<m;i++)for(int k=p[i];k<p[i+1];k++)y[i]+=a[k]*x[c[k]];return y;}
    private static double[] at(int[] p,int[] c,double[] a,double[] x,int n){double[] y=new double[n];for(int i=0;i<x.length;i++)for(int k=p[i];k<p[i+1];k++)y[c[k]]+=a[k]*x[i];return y;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор решить(РазреженнаяМатрица a, Вектор b, double tol, int max) {
        int m=a.rows(),n=a.cols();if(b.size()!=m||!(tol>0&&Double.isFinite(tol))||max<1)throw new IllegalArgumentException();int[] ptr=a.rowPointers(),col=a.columnIndices();double[] av=a.valuesCopy(),u=b.data(),x=new double[n];double beta=norm(u),bn=beta;if(beta==0)return new Вектор(x);scale(u,1/beta);double[] v=at(ptr,col,av,u,n);double alpha=norm(v);if(alpha==0)return new Вектор(x);scale(v,1/alpha);double[] w=v.clone();double rhoBar=alpha,phiBar=beta;for(int i=0;i<max;i++){double[] q=ax(ptr,col,av,v,m);for(int j=0;j<m;j++)q[j]-=alpha*u[j];beta=norm(q);if(beta>0)scale(q,1/beta);u=q;q=at(ptr,col,av,u,n);for(int j=0;j<n;j++)q[j]-=beta*v[j];alpha=norm(q);if(alpha>0)scale(q,1/alpha);v=q;double rho=Math.hypot(rhoBar,beta);if(rho==0)break;double c=rhoBar/rho,s=beta/rho,theta=s*alpha;rhoBar=-c*alpha;double phi=c*phiBar;phiBar=s*phiBar;for(int j=0;j<n;j++){x[j]+=phi/rho*w[j];w[j]=v[j]-theta/rho*w[j];}double[] residual=ax(ptr,col,av,x,m);for(int j=0;j<m;j++)residual[j]-=b.get(j);if(norm(residual)<=tol*bn||norm(at(ptr,col,av,residual,n))<=tol*Math.max(1,a.maxAbs())*bn)return new Вектор(x);}throw new ArithmeticException("LSQR не сошёлся");
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор solve(РазреженнаяМатрица a, Вектор b, double tol, int max) { return решить(a, b, tol, max); }
}
