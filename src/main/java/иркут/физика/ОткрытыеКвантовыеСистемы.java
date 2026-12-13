package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ОткрытыеКвантовыеСистемы {

    private ОткрытыеКвантовыеСистемы() {}
    private static void check(Матрица a,int n){if(a.rows()!=n||a.cols()!=Math.multiplyExact(2,n))throw new IllegalArgumentException("Комплексная матрица");for(double x:a.data())Физика.конечное(x);}
    private static double[] adjoint(double[] a,int n){double[] b=new double[a.length];for(int i=0;i<n;i++)for(int j=0;j<n;j++){b[2*(i*n+j)]=a[2*(j*n+i)];b[2*(i*n+j)+1]=-a[2*(j*n+i)+1];}return b;}
    private static double[] mul(double[] a,double[] b,int n){double[] c=new double[a.length];for(int i=0;i<n;i++)for(int j=0;j<n;j++)for(int k=0;k<n;k++){int u=2*(i*n+k),v=2*(k*n+j),w=2*(i*n+j);c[w]+=a[u]*b[v]-a[u+1]*b[v+1];c[w+1]+=a[u]*b[v+1]+a[u+1]*b[v];}return c;}
    private static double[] plus(double[] a,double[] b,double scale){double[] c=a.clone();for(int i=0;i<c.length;i++)c[i]+=scale*b[i];return c;}
    private static double[] rhs(double[] a,double[] h,double[] l,double[] adj,double[] ll,int n,double rate){double[] x=mul(h,a,n),y=mul(a,h,n),z=mul(mul(l,a,n),adj,n),u=mul(ll,a,n),v=mul(a,ll,n),out=new double[a.length];for(int i=0;i<a.length;i+=2){out[i]=x[i+1]-y[i+1]+rate*(z[i]-.5*u[i]-.5*v[i]);out[i+1]=y[i]-x[i]+rate*(z[i+1]-.5*u[i+1]-.5*v[i+1]);}return out;}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица линдблад(Матрица rho, Матрица h, Матрица jump, double rate, double dt, int steps) {
        int n=rho.rows();check(rho,n);check(h,n);check(jump,n);Физика.неотрицательное(rate);Физика.неотрицательное(dt);if(steps<0)throw new IllegalArgumentException("Шаги");for(int i=0;i<n;i++)for(int j=0;j<n;j++)if(h.get(i,2*j)!=h.get(j,2*i)||h.get(i,2*j+1)!=-h.get(j,2*i+1))throw new IllegalArgumentException("Эрмитов гамильтониан");double[] a=rho.data(),ham=h.data(),l=jump.data(),adj=adjoint(l,n),ll=mul(adj,l,n);for(int k=0;k<steps;k++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();double[] k1=rhs(a,ham,l,adj,ll,n,rate),k2=rhs(plus(a,k1,dt/2),ham,l,adj,ll,n,rate),k3=rhs(plus(a,k2,dt/2),ham,l,adj,ll,n,rate),k4=rhs(plus(a,k3,dt),ham,l,adj,ll,n,rate);for(int i=0;i<a.length;i++)a[i]=Физика.конечное(a[i]+dt*(k1[i]/6+k2[i]/3+k3[i]/3+k4[i]/6));}return new Матрица(n,2*n,a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица lindblad(Матрица rho, Матрица h, Матрица jump, double rate, double dt, int steps) { return линдблад(rho, h, jump, rate, dt, steps); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица затухание_амплитуды(Матрица rho, double rate, double time) {
        check(rho,2);double p=Math.exp(-Физика.неотрицательное(rate)*Физика.неотрицательное(time)),s=Math.sqrt(p);double[] a=rho.data();for(int c=0;c<2;c++){a[c]+=(1-p)*a[6+c];a[2+c]*=s;a[4+c]*=s;a[6+c]*=p;}return new Матрица(2,4,a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица amplitudeDamping(Матрица rho, double rate, double time) { return затухание_амплитуды(rho, rate, time); }
}
