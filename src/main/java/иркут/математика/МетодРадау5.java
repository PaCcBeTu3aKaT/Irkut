package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;

public final class МетодРадау5 {
    private МетодРадау5() {}
    private static final double Q=Math.sqrt(6),C[]={ (4-Q)/10,(4+Q)/10,1};
    private static final double[][] A={{(88-7*Q)/360,(296-169*Q)/1800,(-2+3*Q)/225},{(296+169*Q)/1800,(88+7*Q)/360,(-2-3*Q)/225},{(16-Q)/36,(16+Q)/36,1.0/9}};
    private static double norm(double[] r){double m=0;for(double q:r){if(!Double.isFinite(q))throw new ArithmeticException("Неконечная невязка");m=Math.max(m,Math.abs(q));}return m;}
    private static double[] res(ВекторноеПоле f,double t,double h,double[] y,double[] x){int n=y.length;double[][] k=new double[3][];for(int j=0;j<3;j++){k[j]=f.evaluate(t+C[j]*h,new Вектор(Arrays.copyOfRange(x,j*n,(j+1)*n))).data();if(k[j].length!=n)throw new IllegalArgumentException("Размер поля");norm(k[j]);}double[] r=new double[x.length];for(int j=0;j<3;j++)for(int i=0;i<n;i++){r[j*n+i]=x[j*n+i]-y[i];for(int l=0;l<3;l++)r[j*n+i]-=h*A[j][l]*k[l][i];}return r;}
    private static double[] step(ВекторноеПоле f,double t,double h,double[] y,double tol,int max){int n=y.length;double[] x=new double[Math.multiplyExact(3,n)];for(int s=0;s<3;s++)System.arraycopy(y,0,x,s*n,n);for(int k=0;k<max;k++){double[] r=res(f,t,h,y,x);double m=norm(r);if(m<=tol)return Arrays.copyOfRange(x,2*n,3*n);double[][] j=new double[x.length][x.length];for(int i=0;i<x.length;i++){double[] z=x.clone();z[i]+=Math.sqrt(Math.ulp(1.0))*Math.max(1,Math.abs(z[i]));double[] q=res(f,t,h,y,z);for(int l=0;l<x.length;l++)j[l][i]=(q[l]-r[l])/(z[i]-x[i]);}for(int i=0;i<r.length;i++)r[i]=-r[i];double[] delta=СистемыУравнений.gauss(j,r);boolean ok=false;for(double d=1;d>=1.0/1024;d*=.5){double[] z=x.clone();for(int i=0;i<z.length;i++)z[i]+=d*delta[i];if(norm(res(f,t,h,y,z))<m){x=z;ok=true;break;}}if(!ok)break;}if(norm(res(f,t,h,y,x))<=tol)return Arrays.copyOfRange(x,2*n,3*n);throw new ArithmeticException("Radau5: нет сходимости");}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор адаптивный(ВекторноеПоле f, double t0, double t1, Вектор initial, double h0, double atol, double rtol, int maxAttempts, int maxNewton) {
        if(!Double.isFinite(t0)||!Double.isFinite(t1)||!Double.isFinite(t1-t0)||!(h0>0&&Double.isFinite(h0)&&atol>0&&Double.isFinite(atol)&&rtol>=0&&Double.isFinite(rtol))||maxAttempts<1||maxNewton<1)throw new IllegalArgumentException("Параметры Radau5");double[] y=initial.data();norm(y);double t=t0,dir=Math.signum(t1-t0),h=h0;for(int attempt=0;t!=t1&&attempt<maxAttempts;attempt++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();double dt=dir*Math.min(h,Math.abs(t1-t));if(dt==0||t+dt==t||t+dt/2==t)throw new ArithmeticException("Слишком малый шаг");double ntol=Math.max(Math.ulp(Math.max(1,norm(y)))*16,atol*.01);double[] a,b;try{a=step(f,t,dt,y,ntol,maxNewton);b=step(f,t+dt/2,dt/2,step(f,t,dt/2,y,ntol,maxNewton),ntol,maxNewton);}catch(ArithmeticException e){h=Math.abs(dt)*.5;continue;}double err=0;for(int i=0;i<y.length;i++)err=Math.max(err,Math.abs(a[i]-b[i])/31/(atol+rtol*Math.max(Math.abs(y[i]),Math.abs(b[i]))));if(err<=1){y=b;t=Math.abs(dt)==Math.abs(t1-t)?t1:t+dt;}double fac=err==0?2:Math.min(2,Math.max(.2,.9*Math.pow(err,-1.0/6)));h=Math.abs(dt)*fac;}if(t!=t1)throw new ArithmeticException("Radau5: лимит шагов");return new Вектор(y);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор adaptive(ВекторноеПоле f, double t0, double t1, Вектор initial, double h0, double atol, double rtol, int maxAttempts, int maxNewton) { return адаптивный(f, t0, t1, initial, h0, atol, rtol, maxAttempts, maxNewton); }

}
