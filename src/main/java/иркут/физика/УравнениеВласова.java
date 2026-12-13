package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class УравнениеВласова {
    private УравнениеВласова() {}

    private static double[] fieldFlat(double[] a,int n,int m,double dx,double dv,double coupling,double background,double tol){double[] density=new double[n],edge=new double[n],out=new double[n];double total=0;for(int i=0;i<n;i++){double sum=0;int o=i*m;for(int j=0;j<m;j++){double f=a[o+j];if(!(f>=0&&Double.isFinite(f)))throw new ArithmeticException("Распределение");sum+=f*dv;}density[i]=sum-background;total+=density[i];}double average=total/n;if(Math.abs(average)>tol)throw new IllegalArgumentException("Нейтральность Власова");double e=0,mean=0;for(int i=0;i<n;i++){e+=dx*coupling*(density[i]-average);edge[i]=e;mean+=e/n;}for(int i=0;i<n;i++)out[i]=Физика.конечное(.5*(edge[i]+edge[(i+n-1)%n])-mean);return out;}


    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор электрическое_поле(Матрица distribution, double dx, double dv, double coupling, double background, double tolerance) {
        Физика.положительное(dx);Физика.положительное(dv);Физика.конечное(coupling);if(!(background>=0&&Double.isFinite(background)&&tolerance>=0&&Double.isFinite(tolerance)))throw new IllegalArgumentException();return new Вектор(fieldFlat(distribution.data(),distribution.rows(),distribution.cols(),dx,dv,coupling,background,tolerance));
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор electricField(Матрица distribution, double dx, double dv, double coupling, double background, double tolerance) { return электрическое_поле(distribution, dx, dv, coupling, background, tolerance); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица власов_пуассон(Матрица initial, double dx, double vMin, double dv, double coupling, double chargeMass, double background, double tolerance, double dt, int steps) {
        Физика.положительное(dx);Физика.положительное(dv);Физика.конечное(vMin);Физика.конечное(coupling);Физика.конечное(chargeMass);if(!(background>=0&&Double.isFinite(background)&&tolerance>=0&&Double.isFinite(tolerance)&&dt>=0&&Double.isFinite(dt))||steps<0)throw new IllegalArgumentException();int n=initial.rows(),m=initial.cols();double[] v=new double[m];for(int j=0;j<m;j++){v[j]=Физика.конечное(vMin+j*dv);if(!(Math.abs(v[j])*dt/dx<=1))throw new IllegalArgumentException("CFL x");}double[] a=initial.data(),b=steps>0?new double[a.length]:null;fieldFlat(a,n,m,dx,dv,coupling,background,tolerance);for(int k=0;k<steps;k++){СеткаРасчёта.cancel();for(int i=0;i<n;i++){int o=i*m;for(int j=0;j<m;j++){double c=Math.abs(v[j])*dt/dx;int upstream=(v[j]>=0?(i+n-1)%n:(i+1)%n)*m;b[o+j]=(1-c)*a[o+j]+c*a[upstream+j];}}double[] e=fieldFlat(b,n,m,dx,dv,coupling,background,tolerance);for(int i=0;i<n;i++){int o=i*m;double c=chargeMass*e[i]*dt/dv;if(!(Math.abs(c)<=1))throw new IllegalArgumentException("CFL v");for(int j=0;j<m;j++){double right=j==m-1?0:c*(c>=0?b[o+j]:b[o+j+1]),left=j==0?0:c*(c>=0?b[o+j-1]:b[o+j]);a[o+j]=Физика.конечное(b[o+j]-right+left);}}}fieldFlat(a,n,m,dx,dv,coupling,background,tolerance);return new Матрица(n,m,a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица vlasovPoisson(Матрица initial, double dx, double vMin, double dv, double coupling, double chargeMass, double background, double tolerance, double dt, int steps) { return власов_пуассон(initial, dx, vMin, dv, coupling, chargeMass, background, tolerance, dt, steps); }
}
