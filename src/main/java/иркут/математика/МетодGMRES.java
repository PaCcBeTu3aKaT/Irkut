package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;

public final class МетодGMRES {
    private МетодGMRES() {}
    private static double norm(double[] x){double s=иркут.наука.внутреннее.Ядро.norm(x);if(!Double.isFinite(s))throw new ArithmeticException("Неконечная норма");return s;}
    private static double dot(double[] a,double[] b){double s=иркут.наука.внутреннее.Ядро.dot(a,b);return s;}
    static double[] run(java.util.function.Function<double[],double[]> a,double[] b,int restart,int max,double tol){int n=b.length;if(restart<1||max<1||!(tol>0&&tol<1))throw new IllegalArgumentException("Параметры GMRES");int m=Math.min(n,restart);double[] x=new double[n];double bn=norm(b);if(bn==0)return x;int count=0;while(count<max){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();double[] r=a.apply(x);for(int i=0;i<n;i++)r[i]=b[i]-r[i];double beta=norm(r);if(beta/bn<=tol)return x;double[][] v=new double[m+1][n],h=new double[m+1][m];double[] c=new double[m],s=new double[m],g=new double[m+1];g[0]=beta;for(int i=0;i<n;i++)v[0][i]=r[i]/beta;int k=0;while(k<m&&count<max){double[] w=a.apply(v[k]);for(int pass=0;pass<2;pass++)for(int j=0;j<=k;j++){double p=dot(w,v[j]);h[j][k]+=p;for(int i=0;i<n;i++)w[i]-=p*v[j][i];}double z=norm(w);h[k+1][k]=z;if(z>0)for(int i=0;i<n;i++)v[k+1][i]=w[i]/z;for(int j=0;j<k;j++){double u=h[j][k],l=h[j+1][k];h[j][k]=c[j]*u+s[j]*l;h[j+1][k]=-s[j]*u+c[j]*l;}double d=Math.hypot(h[k][k],h[k+1][k]);if(d==0||!Double.isFinite(d))throw new ArithmeticException("GMRES: вырожденная система");c[k]=h[k][k]/d;s[k]=h[k+1][k]/d;h[k][k]=d;h[k+1][k]=0;g[k+1]=-s[k]*g[k];g[k]*=c[k];k++;count++;if(Math.abs(g[k])/bn<=tol||z==0)break;}double[] y=new double[k];for(int i=k-1;i>=0;i--){double z=g[i];for(int j=i+1;j<k;j++)z-=h[i][j]*y[j];y[i]=z/h[i][i];}for(int j=0;j<k;j++)for(int i=0;i<n;i++)x[i]+=y[j]*v[j][i];}double[] r=a.apply(x);for(int i=0;i<n;i++)r[i]-=b[i];if(norm(r)/bn<=tol)return x;throw new ArithmeticException("GMRES: нет сходимости");}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор решить(Матрица a, Вектор b, int restart, int max, double tolerance) {
        if(a.rows()!=a.cols()||a.rows()!=b.size())throw new IllegalArgumentException("Размер");double[] q=a.data();double scale=0;for(double v:q){if(!Double.isFinite(v))throw new IllegalArgumentException("Матрица");scale=Math.max(scale,Math.abs(v));}double as=scale==0?1:scale;for(int i=0;i<q.length;i++)q[i]/=as;int n=b.size();return scaled(x->{double[] y=new double[n];for(int i=0;i<n;i++)for(int j=0;j<n;j++)y[i]=Math.fma(q[i*n+j],x[j],y[i]);return y;},b.data(),as,null,restart,max,tolerance);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор solve(Матрица a, Вектор b, int restart, int max, double tolerance) { return решить(a, b, restart, max, tolerance); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор разреженное(РазреженнаяМатрица a, Вектор b, int restart, int max, double tolerance) {
        if(a.rows()!=a.cols()||a.rows()!=b.size())throw new IllegalArgumentException("Размер");double as=a.maxAbs();if(as==0)as=1;double scale=as;return scaled(x->a.mulDivided(x,scale,null),b.data(),as,null,restart,max,tolerance);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор sparse(РазреженнаяМатрица a, Вектор b, int restart, int max, double tolerance) { return разреженное(a, b, restart, max, tolerance); }

    private static Вектор scaled(java.util.function.Function<double[],double[]> op,double[] rhs,double as,double[] diagonal,int restart,int max,double tol){double bs=0;for(double q:rhs){if(!Double.isFinite(q))throw new IllegalArgumentException("Правая часть");bs=Math.max(bs,Math.abs(q));}if(bs==0)bs=1;for(int i=0;i<rhs.length;i++)rhs[i]/=bs;double[] x=run(op,rhs,restart,max,tol);for(int i=0;i<x.length;i++){double a=diagonal==null?as:diagonal[i];double ratio=bs/a,v=x[i]*ratio;if(x[i]==0){x[i]=0;continue;}if(!Double.isFinite(v)||Math.abs(ratio)<Double.MIN_NORMAL||v==0)v=new java.math.BigDecimal(x[i]).multiply(new java.math.BigDecimal(bs)).divide(new java.math.BigDecimal(a),java.math.MathContext.DECIMAL128).doubleValue();if(!Double.isFinite(v))throw new ArithmeticException("Переполнение решения");x[i]=v;}return new Вектор(x);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор разреженное_якоби(РазреженнаяМатрица a,Вектор b,int restart,int max,double tolerance){if(a.rows()!=a.cols()||a.rows()!=b.size())throw new IllegalArgumentException("Размер");double[] d=new double[b.size()];for(int i=0;i<d.length;i++){d[i]=a.get(i,i);if(d[i]==0)throw new IllegalArgumentException("Нулевая диагональ Якоби");}return scaled(x->a.mulDivided(x,1,d),b.data(),1,d,restart,max,tolerance);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор sparseJacobi(РазреженнаяМатрица a,Вектор b,int restart,int max,double tolerance){return разреженное_якоби(a,b,restart,max,tolerance);}
}
