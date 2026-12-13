package иркут.математика;

import java.util.function.DoubleBinaryOperator;

public final class АдаптивныеОДУ {
    private АдаптивныеОДУ() {}
    private static double finite(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечное значение ОДУ");return x;}
    private static double rk(DoubleBinaryOperator f,double t,double y,double h){double k1=finite(f.applyAsDouble(t,y));double k2=finite(f.applyAsDouble(t+h/2,finite(y+h*k1/2)));double k3=finite(f.applyAsDouble(t+h/2,finite(y+h*k2/2)));double k4=finite(f.applyAsDouble(t+h,finite(y+h*k3)));return finite(y+h*(k1/6+k2/3+k3/3+k4/6));}
    public static double рунге_кутта(DoubleBinaryOperator f,double start,double end,double y,double initialStep,double atol,double rtol,int maxAttempts){
        if(f==null||!Double.isFinite(start)||!Double.isFinite(end)||!Double.isFinite(end-start)||!Double.isFinite(y)||!(initialStep>0&&Double.isFinite(initialStep))||!(atol>0&&Double.isFinite(atol))||!(rtol>=0&&Double.isFinite(rtol))||maxAttempts<1||maxAttempts>1_000_000)throw new IllegalArgumentException("Параметры ОДУ");
        if(start==end)return y;double dir=Math.copySign(1,end-start),t=start,h=dir*initialStep;
        for(int attempt=0;attempt<maxAttempts;attempt++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            boolean last=Math.abs(h)>=Math.abs(end-t);if(last)h=end-t;if(t+h==t||t+h/2==t||t+h/2==t+h)throw new ArithmeticException("Предел шага ОДУ");
            double coarse=rk(f,t,y,h),half=rk(f,t,y,h/2),fine=rk(f,t+h/2,half,h/2);double correction=finite((fine-coarse)/15),err=Math.abs(correction),scale=finite(atol+rtol*Math.max(Math.abs(y),Math.abs(fine)));
            if(err<=scale){y=finite(fine+correction);if(last)return y;t+=h;}
            double factor=err==0?4:Math.max(.1,Math.min(4,.9*Math.pow(scale/err,.2)));h*=factor;if(!Double.isFinite(h))h=dir*Math.abs(end-t);
        }
        throw new ArithmeticException("Исчерпан лимит попыток ОДУ");
    }
    public static double rk4Adaptive(DoubleBinaryOperator f,double start,double end,double y,double initialStep,double atol,double rtol,int maxAttempts){return рунге_кутта(f,start,end,y,initialStep,atol,rtol,maxAttempts);}
    private static double[] evaluate(java.util.function.BiFunction<Double,double[],double[]> f,double t,double[] y){double[] v=f.apply(t,y.clone());if(v==null||v.length!=y.length)throw new IllegalArgumentException("Размер производной");v=v.clone();for(double x:v)finite(x);return v;}
    private static double[] stage(double[] y,double[] k,double h){double[] out=new double[y.length];for(int i=0;i<y.length;i++)out[i]=finite(y[i]+h*k[i]);return out;}
    private static double[] rkSystem(java.util.function.BiFunction<Double,double[],double[]> f,double t,double[] y,double h){double[] a=evaluate(f,t,y),b=evaluate(f,t+h/2,stage(y,a,h/2)),c=evaluate(f,t+h/2,stage(y,b,h/2)),d=evaluate(f,t+h,stage(y,c,h));double[] z=y.clone();for(int i=0;i<z.length;i++)z[i]=finite(y[i]+h*(a[i]/6+b[i]/3+c[i]/3+d[i]/6));return z;}
    public static double[] система_рунге_кутта(java.util.function.BiFunction<Double,double[],double[]> f,double start,double end,double[] initial,double initialStep,double atol,double rtol,int maxAttempts){
        if(f==null||initial==null||initial.length==0||!Double.isFinite(start)||!Double.isFinite(end)||!Double.isFinite(end-start)||!(initialStep>0&&Double.isFinite(initialStep))||!(atol>0&&Double.isFinite(atol))||!(rtol>=0&&Double.isFinite(rtol))||maxAttempts<1)throw new IllegalArgumentException("Параметры системы ОДУ");
        double[] y=initial.clone();for(double v:y)finite(v);if(start==end)return y;double dir=Math.copySign(1,end-start),t=start,h=dir*initialStep;
        for(int attempt=0;attempt<maxAttempts;attempt++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();boolean last=Math.abs(h)>=Math.abs(end-t);if(last)h=end-t;if(t+h==t||t+h/2==t||t+h/2==t+h)throw new ArithmeticException("Предел шага ОДУ");
            double[] coarse=rkSystem(f,t,y,h),half=rkSystem(f,t,y,h/2),fine=rkSystem(f,t+h/2,half,h/2);double err=0;
            for(int i=0;i<y.length;i++){double correction=finite((fine[i]-coarse[i])/15),scale=finite(atol+rtol*Math.max(Math.abs(y[i]),Math.abs(fine[i])));err=Math.max(err,Math.abs(correction)/scale);fine[i]=finite(fine[i]+correction);}
            if(err<=1){y=fine;if(last)return y;t+=h;}double factor=err==0?4:Math.max(.1,Math.min(4,.9*Math.pow(1/err,.2)));h*=factor;if(!Double.isFinite(h))h=dir*Math.abs(end-t);
        }
        throw new ArithmeticException("Исчерпан лимит попыток ОДУ");
    }
    public static double[] rk4System(java.util.function.BiFunction<Double,double[],double[]> f,double start,double end,double[] initial,double initialStep,double atol,double rtol,int maxAttempts){return система_рунге_кутта(f,start,end,initial,initialStep,atol,rtol,maxAttempts);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор система_векторов(ВекторноеПоле f,double start,double end,Вектор initial,double initialStep,double atol,double rtol,int maxAttempts){java.util.Objects.requireNonNull(f);return new Вектор(система_рунге_кутта((t,y)->f.вычислить(t,new Вектор(y)).данные(),start,end,initial.данные(),initialStep,atol,rtol,maxAttempts));}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор rk4Vector(ВекторноеПоле f,double start,double end,Вектор initial,double initialStep,double atol,double rtol,int maxAttempts){return система_векторов(f,start,end,initial,initialStep,atol,rtol,maxAttempts);}
    private static double scaledResidual(double[] x,double[] y,double[] f,double h,double atol,double rtol,double[] residual){double norm=0;for(int i=0;i<x.length;i++){residual[i]=finite((x[i]-y[i])-h*f[i]);double scale=finite(atol+rtol*Math.max(Math.abs(x[i]),Math.abs(y[i])));norm=Math.max(norm,Math.abs(residual[i])/scale);}return norm;}
    private static double[] implicitStep(java.util.function.BiFunction<Double,double[],double[]> f,double t,double[] y,double h,double atol,double rtol,int maxNewton){
        int n=y.length;double[] x=y.clone(),r=new double[n];
        for(int iter=0;iter<=maxNewton;iter++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();double[] fx=evaluate(f,t+h,x);double norm=scaledResidual(x,y,fx,h,atol,rtol,r);if(norm<=.02)return x;if(iter==maxNewton)return null;
            double[][] j=new double[n][n];for(int c=0;c<n;c++){double[] z=x.clone();double step=Math.sqrt(Math.ulp(1.0))*Math.max(1,Math.abs(x[c]));z[c]=x[c]+step;if(!Double.isFinite(z[c]))z[c]=x[c]-step;step=z[c]-x[c];if(step==0||!Double.isFinite(step))return null;double[] fz=evaluate(f,t+h,z);for(int i=0;i<n;i++)j[i][c]=finite((i==c?1:0)-h*((fz[i]-fx[i])/step));}
            double[] delta;try{delta=СистемыУравнений.gauss(j,r);}catch(ArithmeticException e){return null;}boolean moved=false;
            for(double damping=1;damping>=1.0/128;damping*=.5){double[] z=new double[n];boolean valid=true;for(int i=0;i<n;i++){z[i]=x[i]-damping*delta[i];valid&=Double.isFinite(z[i]);}if(!valid)continue;double[] rz=new double[n];double normZ=scaledResidual(z,y,evaluate(f,t+h,z),h,atol,rtol,rz);if(normZ<norm){x=z;moved=true;break;}}
            if(!moved)return null;
        }return null;
    }
    public static double[] неявная_система(java.util.function.BiFunction<Double,double[],double[]> f,double start,double end,double[] initial,double initialStep,double atol,double rtol,int maxAttempts,int maxNewton){
        if(f==null||initial==null||initial.length==0||!Double.isFinite(start)||!Double.isFinite(end)||!Double.isFinite(end-start)||!(initialStep>0&&Double.isFinite(initialStep))||!(atol>0&&Double.isFinite(atol))||!(rtol>=0&&Double.isFinite(rtol))||maxAttempts<1||maxNewton<1)throw new IllegalArgumentException("Параметры неявной системы ОДУ");double[] y=initial.clone();for(double v:y)finite(v);if(start==end)return y;double dir=Math.copySign(1,end-start),t=start,h=dir*initialStep;
        for(int attempt=0;attempt<maxAttempts;attempt++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();boolean last=Math.abs(h)>=Math.abs(end-t);if(last)h=end-t;if(t+h==t||t+h/2==t||t+h/2==t+h)throw new ArithmeticException("Предел шага ОДУ");
            double[] coarse=implicitStep(f,t,y,h,atol,rtol,maxNewton),half=implicitStep(f,t,y,h/2,atol,rtol,maxNewton);if(coarse==null||half==null){h*=.5;continue;}double[] fine=implicitStep(f,t+h/2,half,h/2,atol,rtol,maxNewton);if(fine==null){h*=.5;continue;}
            double err=0;for(int i=0;i<y.length;i++){double scale=finite(atol+rtol*Math.max(Math.abs(y[i]),Math.abs(fine[i])));err=Math.max(err,Math.abs(fine[i]-coarse[i])/scale);}if(err<=1){y=fine;if(last)return y;t+=h;}double factor=err==0?4:Math.max(.1,Math.min(4,.9*Math.sqrt(1/err)));h*=factor;if(!Double.isFinite(h))h=dir*Math.abs(end-t);
        }throw new ArithmeticException("Исчерпан лимит попыток неявной системы ОДУ");
    }
    public static double[] backwardEulerSystem(java.util.function.BiFunction<Double,double[],double[]> f,double start,double end,double[] initial,double initialStep,double atol,double rtol,int maxAttempts,int maxNewton){return неявная_система(f,start,end,initial,initialStep,atol,rtol,maxAttempts,maxNewton);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор неявная_система_векторов(ВекторноеПоле f,double start,double end,Вектор initial,double initialStep,double atol,double rtol,int maxAttempts,int maxNewton){java.util.Objects.requireNonNull(f);return new Вектор(неявная_система((t,y)->f.вычислить(t,new Вектор(y)).данные(),start,end,initial.данные(),initialStep,atol,rtol,maxAttempts,maxNewton));}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор backwardEulerVector(ВекторноеПоле f,double start,double end,Вектор initial,double initialStep,double atol,double rtol,int maxAttempts,int maxNewton){return неявная_система_векторов(f,start,end,initial,initialStep,atol,rtol,maxAttempts,maxNewton);}
}
