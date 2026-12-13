package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;

public final class МетодыРадау {
    private МетодыРадау() {}
    private static final double[][] A={{5.0/12,-1.0/12},{.75,.25}};
    private static double norm(double[] x){double m=0;for(double v:x){if(!Double.isFinite(v))throw new ArithmeticException("Неконечная невязка");m=Math.max(m,Math.abs(v));}return m;}
    private static double[] res(ВекторноеПоле f,double t,double h,double[] y,double[] x){int n=y.length;double[][] k=new double[2][];for(int s=0;s<2;s++){k[s]=f.evaluate(t+(s==0?h/3:h),new Вектор(Arrays.copyOfRange(x,s*n,(s+1)*n))).data();if(k[s].length!=n)throw new IllegalArgumentException("Размер поля");norm(k[s]);}double[] r=new double[x.length];for(int s=0;s<2;s++)for(int i=0;i<n;i++)r[s*n+i]=x[s*n+i]-y[i]-h*(A[s][0]*k[0][i]+A[s][1]*k[1][i]);return r;}
    private static double[] step(ВекторноеПоле f,double t,double h,double[] y,double tol,int max){int n=y.length;double[] x=new double[Math.multiplyExact(2,n)];System.arraycopy(y,0,x,0,n);System.arraycopy(y,0,x,n,n);for(int it=0;it<max;it++){double[] r=res(f,t,h,y,x);double m=norm(r);if(m<=tol)return Arrays.copyOfRange(x,n,2*n);double[][] j=new double[x.length][x.length];for(int k=0;k<x.length;k++){double[] z=x.clone();z[k]+=Math.sqrt(Math.ulp(1.0))*Math.max(1,Math.abs(z[k]));double d=z[k]-x[k];double[] q=res(f,t,h,y,z);for(int i=0;i<x.length;i++)j[i][k]=(q[i]-r[i])/d;}for(int i=0;i<r.length;i++)r[i]=-r[i];double[] d=СистемыУравнений.gauss(j,r);boolean ok=false;for(double a=1;a>=1.0/1024;a*=.5){double[] z=x.clone();for(int i=0;i<x.length;i++)z[i]+=a*d[i];if(norm(res(f,t,h,y,z))<m){x=z;ok=true;break;}}if(!ok)break;}if(norm(res(f,t,h,y,x))<=tol)return Arrays.copyOfRange(x,n,2*n);throw new ArithmeticException("Радау: нет сходимости");}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор радау3(ВекторноеПоле f, double t0, double t1, Вектор initial, int steps, double tolerance, int maxNewton) {
        if(!Double.isFinite(t0)||!Double.isFinite(t1)||steps<1||maxNewton<1||!(tolerance>0&&Double.isFinite(tolerance)))throw new IllegalArgumentException("Параметры Радау");double[] y=initial.data();norm(y);if(t0==t1)return initial;double h=(t1-t0)/steps;if(!Double.isFinite(h)||h==0||t0+h==t0)throw new ArithmeticException("Шаг");for(int i=0;i<steps;i++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();y=step(f,t0+i*h,h,y,tolerance,maxNewton);}return new Вектор(y);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор radau3(ВекторноеПоле f, double t0, double t1, Вектор initial, int steps, double tolerance, int maxNewton) { return радау3(f, t0, t1, initial, steps, tolerance, maxNewton); }
}
