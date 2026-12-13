package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;

public final class МетодБиКГСтаб {
    private МетодБиКГСтаб() {}
    private static double dot(double[] a,double[] b){double s=иркут.наука.внутреннее.Ядро.dot(a,b);if(!Double.isFinite(s))throw new ArithmeticException("Неконечное произведение");return s;}
    private static double norm(double[] a){double s=иркут.наука.внутреннее.Ядро.norm(a);return s;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор решить(РазреженнаяМатрица a, Вектор b, double tol, int max, boolean jacobi) {
        int n=b.size();if(a.rows()!=n||a.cols()!=n||!(tol>0&&tol<1)||max<1)throw new IllegalArgumentException("Параметры BiCGSTAB");
        double[] rhs=b.data(),x=new double[n],d=jacobi?new double[n]:null;double bs=0,as=a.maxAbs();for(double q:rhs){if(!Double.isFinite(q))throw new IllegalArgumentException("Правая часть");bs=Math.max(bs,Math.abs(q));}if(bs==0)return new Вектор(x);if(as==0)throw new ArithmeticException("Нулевая матрица");
        for(int i=0;i<n;i++){rhs[i]/=bs;if(jacobi){d[i]=a.get(i,i);if(d[i]==0)throw new IllegalArgumentException("Нулевая диагональ Якоби");}}
        double[] r=rhs.clone(),r0=r.clone(),p=new double[n],v=new double[n];double bn=norm(rhs),rhoOld=1,alpha=1,omega=1;
        for(int k=0;k<max;k++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();double rho=dot(r0,r);if(rho==0||omega==0)throw new ArithmeticException("BiCGSTAB: breakdown");double beta=(rho/rhoOld)*(alpha/omega);for(int i=0;i<n;i++)p[i]=r[i]+beta*(p[i]-omega*v[i]);
            v=a.mulDivided(p,as,d);double den=dot(r0,v);if(den==0)throw new ArithmeticException("BiCGSTAB: breakdown");alpha=rho/den;double[] s=new double[n];for(int i=0;i<n;i++){s[i]=r[i]-alpha*v[i];x[i]+=alpha*p[i];}
            if(norm(s)/bn<=tol)return finish(a,x,rhs,bs,as,d,tol,bn);
            double[] t=a.mulDivided(s,as,d);double tt=dot(t,t);if(tt==0)throw new ArithmeticException("BiCGSTAB: breakdown");omega=dot(t,s)/tt;for(int i=0;i<n;i++){x[i]+=omega*s[i];r[i]=s[i]-omega*t[i];}
            if(norm(r)/bn<=tol)return finish(a,x,rhs,bs,as,d,tol,bn);rhoOld=rho;
        }throw new ArithmeticException("BiCGSTAB: нет сходимости");
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор solve(РазреженнаяМатрица a, Вектор b, double tol, int max, boolean jacobi) { return решить(a, b, tol, max, jacobi); }

    private static Вектор finish(РазреженнаяМатрица a,double[] x,double[] rhs,double bs,double as,double[] d,double tol,double bn){
        double[] res=a.mulDivided(x,as,d);for(int i=0;i<res.length;i++)res[i]-=rhs[i];if(!(norm(res)/bn<=tol))throw new ArithmeticException("BiCGSTAB: потеря точности");
        for(int i=0;i<x.length;i++){if(x[i]==0)continue;double den=d==null?as:d[i],ratio=bs/den,v=x[i]*ratio;if(!Double.isFinite(v)||Math.abs(ratio)<Double.MIN_NORMAL||v==0)v=new BigDecimal(x[i]).multiply(new BigDecimal(bs)).divide(new BigDecimal(den),MathContext.DECIMAL128).doubleValue();if(!Double.isFinite(v))throw new ArithmeticException("Переполнение решения");x[i]=v;}return new Вектор(x);
    }
}
