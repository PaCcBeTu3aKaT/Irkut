package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.BigInteger;

public final class МетодыBDF {
    private МетодыBDF() {}
    private static double[] field(ВекторноеПоле f,double t,double[] x){double[] v=f.evaluate(t,new Вектор(x)).data();if(v.length!=x.length)throw new IllegalArgumentException("Размер поля");for(double q:v)if(!Double.isFinite(q))throw new ArithmeticException("Неконечное поле");return v;}
    private static double[] residual(ВекторноеПоле f,double t,double h,double a,double[] rhs,double[] x){double[] r=field(f,t,x);for(int i=0;i<r.length;i++){r[i]=a*x[i]-rhs[i]-h*r[i];if(!Double.isFinite(r[i]))throw new ArithmeticException("Неконечная невязка");}return r;}
    private static double norm(double[] r){double n=0;for(double v:r)n=Math.max(n,Math.abs(v));return n;}
    static double[] solve(ВекторноеПоле f,double t,double h,double a,double[] rhs,double[] start,double tol,int max){double[] x=start.clone();int n=x.length;for(int it=0;it<max;it++){double[] r=residual(f,t,h,a,rhs,x);double rn=norm(r);if(rn<=tol)return x;double[][] j=new double[n][n];for(int k=0;k<n;k++){double[] v=x.clone();v[k]+=Math.sqrt(Math.ulp(1.0))*Math.max(1,Math.abs(x[k]));double d=v[k]-x[k];double[] q=residual(f,t,h,a,rhs,v);for(int i=0;i<n;i++)j[i][k]=(q[i]-r[i])/d;}for(int i=0;i<n;i++)r[i]=-r[i];double[] delta=СистемыУравнений.gauss(j,r);boolean accepted=false;for(double scale=1;scale>=1.0/1024;scale*=.5){double[] v=x.clone();for(int i=0;i<n;i++)v[i]+=scale*delta[i];if(norm(residual(f,t,h,a,rhs,v))<rn){x=v;accepted=true;break;}}if(!accepted)break;}if(norm(residual(f,t,h,a,rhs,x))<=tol)return x;throw new ArithmeticException("BDF: нет сходимости");}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор бдф2(ВекторноеПоле f, double t0, double t1, Вектор initial, int steps, double tolerance, int maxNewton) {
        if(!Double.isFinite(t0)||!Double.isFinite(t1)||steps<1||!(tolerance>0&&Double.isFinite(tolerance))||maxNewton<1)throw new IllegalArgumentException("Параметры BDF");double h=(t1-t0)/steps;if(!Double.isFinite(h))throw new IllegalArgumentException("Шаг");double[] y=initial.data();for(double q:y)if(!Double.isFinite(q))throw new IllegalArgumentException("Начальное состояние");if(t0==t1)return initial;if(h==0||t0+h==t0)throw new ArithmeticException("Шаг ниже точности");double[] prev=y;y=solve(f,t0+h,h,1,prev,prev,tolerance,maxNewton);for(int j=1;j<steps;j++){int k=j+1;if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();double[] rhs=new double[y.length];for(int i=0;i<rhs.length;i++)rhs[i]=2*y[i]-.5*prev[i];double[] next=solve(f,k==steps?t1:t0+k*h,h,1.5,rhs,y,tolerance,maxNewton);prev=y;y=next;}return new Вектор(y);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор bdf2(ВекторноеПоле f, double t0, double t1, Вектор initial, int steps, double tolerance, int maxNewton) { return бдф2(f, t0, t1, initial, steps, tolerance, maxNewton); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор адаптивный_бдф2(ВекторноеПоле f,double t0,double t1,Вектор initial,double initialStep,double absTol,double relTol,int maxAttempts,int maxNewton){
        if(!Double.isFinite(t0)||!Double.isFinite(t1)||!Double.isFinite(t1-t0)||!(initialStep>0&&Double.isFinite(initialStep))||!(absTol>0&&Double.isFinite(absTol))||!(relTol>=0&&Double.isFinite(relTol))||maxAttempts<1||maxNewton<1)throw new IllegalArgumentException("Параметры адаптивного BDF");
        double[] y=initial.data();for(double q:y)if(!Double.isFinite(q))throw new IllegalArgumentException("Начальное состояние");if(t0==t1)return initial;
        double t=t0,dir=Math.signum(t1-t0),h=dir*Math.min(initialStep,Math.abs(t1-t0)),previousStep=0;double[] previous=null;double ntol=Math.max(Double.MIN_VALUE,absTol*.05);
        for(int it=0;it<maxAttempts;it++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();double rem=t1-t;if(Math.abs(h)>Math.abs(rem))h=rem;double end=h==rem?t1:t+h;if(end==t)throw new ArithmeticException("Шаг ниже точности");h=end-t;double[] low,high;
            try{low=solve(f,end,h,1,y,y,ntol,maxNewton);if(previous==null){double half=h*.5;if(t+half==t||t+half==end)throw new ArithmeticException("Шаг ниже точности");double[] mid=solve(f,t+half,half,1,y,y,ntol,maxNewton);high=solve(f,end,half,1,mid,mid,ntol,maxNewton);}else{double ratio=h/previousStep,a=(1+2*ratio)/(1+ratio);double[] rhs=new double[y.length];for(int i=0;i<rhs.length;i++)rhs[i]=(1+ratio)*y[i]-ratio*ratio/(1+ratio)*previous[i];high=solve(f,end,h,a,rhs,low,ntol,maxNewton);}}
            catch(ArithmeticException ex){h*=.5;continue;}
            double error=0;for(int i=0;i<y.length;i++){double scale=absTol+relTol*Math.max(Math.abs(high[i]),Math.abs(y[i]));if(!Double.isFinite(scale))throw new ArithmeticException("Масштаб погрешности");error=Math.max(error,Math.abs(high[i]-low[i])/scale);}
            double factor=error==0?2:Math.max(.2,Math.min(2,.8/Math.sqrt(error)));if(error<=1){previous=y;y=high;previousStep=h;t=end;if(t==t1)return new Вектор(y);h*=factor;}else h*=Math.min(.8,factor);
        }throw new ArithmeticException("BDF: исчерпан лимит попыток");
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор bdf2Adaptive(ВекторноеПоле f,double t0,double t1,Вектор initial,double initialStep,double absTol,double relTol,int maxAttempts,int maxNewton){return адаптивный_бдф2(f,t0,t1,initial,initialStep,absTol,relTol,maxAttempts,maxNewton);}


    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор бдф2_разреженный(ВекторноеПоле f,double t0,double t1,Вектор initial,РазреженнаяМатрица pattern,int steps,double tol,int maxNewton,int maxLinear){int n=initial.size();if(pattern.rows()!=n||pattern.cols()!=n||steps<1||maxNewton<1||maxLinear<1||!(tol>0&&tol<1)||!Double.isFinite(t0)||!Double.isFinite(t1)||!Double.isFinite(t1-t0))throw new IllegalArgumentException("Параметры BDF");for(double q:initial.data())if(!Double.isFinite(q))throw new IllegalArgumentException("Начальное состояние");if(t0==t1)return initial;int[] ptr=pattern.rowPointers(),col=pattern.columnIndices(),p=new int[n+1],c=new int[Math.addExact(col.length,n)];int z=0;for(int i=0;i<n;i++){p[i]=z;boolean diag=false;for(int k=ptr[i];k<ptr[i+1];k++){if(!diag&&col[k]>=i){c[z++]=i;diag=true;}if(col[k]!=i)c[z++]=col[k];}if(!diag)c[z++]=i;}p[n]=z;РазреженнаяМатрица sparsity=new РазреженнаяМатрица(n,n,p,Arrays.copyOf(c,z),new double[z]);double h=(t1-t0)/steps;if(h==0||t0+h==t0)throw new ArithmeticException("Шаг");Вектор previous=initial,y=initial;for(int k=1;k<=steps;k++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();double t=k==steps?t1:t0+k*h,a=k==1?1:1.5;Вектор rhs=k==1?y:y.mul(2).sub(previous.mul(.5));Вектор next=РазреженныйНьютон.solve((unused,x)->{Вектор v=f.evaluate(t,x);if(v.size()!=n)throw new IllegalArgumentException("Размер поля");return x.mul(a).sub(rhs).sub(v.mul(h));},y,sparsity,tol,maxNewton,maxLinear);previous=y;y=next;if(k==steps)break;}return y;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор bdf2Sparse(ВекторноеПоле f,double t0,double t1,Вектор initial,РазреженнаяМатрица pattern,int steps,double tol,int maxNewton,int maxLinear){return бдф2_разреженный(f,t0,t1,initial,pattern,steps,tol,maxNewton,maxLinear);}

}
