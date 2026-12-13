package иркут.математика;

public final class ДифференциальноАлгебраические {
    private ДифференциальноАлгебраические() {}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор неявный_эйлер(ВекторноеПоле equations,int differentialCount,double t0,double t1,Вектор initial,int steps,double tolerance,int iterations){
        if(equations==null||initial==null||differentialCount<1||differentialCount>=initial.размер()||!Double.isFinite(t0)||!Double.isFinite(t1)||steps<1||!(tolerance>0&&Double.isFinite(tolerance))||iterations<1)throw new IllegalArgumentException("Параметры ДАУ");
        double[] y=initial.данные();int n=y.length;for(double a:y)finite(a);
        double[] f=eval(equations,t0,y);
        for(int i=differentialCount;i<n;i++)if(Math.abs(f[i])>tolerance)throw new IllegalArgumentException("Несогласованные начальные условия ДАУ");
        if(t1==t0)return initial;
        double h=(t1-t0)/steps;
        if(!Double.isFinite(h)||h==0||t0+h==t0)throw new IllegalArgumentException("Шаг ДАУ");
        for(int step=0;step<steps;step++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            double t=step==steps-1?t1:t0+(step+1)*h;
            double[] z=y.clone(),r=residual(equations,t,z,y,h,differentialCount);
            int k=0;
            while(max(r)>tolerance&&k++<iterations){
                double[][] jac=new double[n][n];
                for(int j=0;j<n;j++){
                    double[] q=z.clone();double delta=Math.sqrt(Math.ulp(1.0))*Math.max(1,Math.abs(z[j]));q[j]=finite(z[j]+delta);delta=q[j]-z[j];
                    double[] r1=residual(equations,t,q,y,h,differentialCount);
                    for(int i=0;i<n;i++)jac[i][j]=finite((r1[i]-r[i])/delta);
                }
                double[] rhs=r.clone();for(int i=0;i<n;i++)rhs[i]=-rhs[i];
                double[] correction=СистемыУравнений.gauss(jac,rhs);double base=max(r);boolean accepted=false;
                for(double scale=1;scale>=1.0/1024;scale*=.5){
                    double[] candidate=z.clone();for(int i=0;i<n;i++)candidate[i]=finite(candidate[i]+scale*correction[i]);
                    double[] test=residual(equations,t,candidate,y,h,differentialCount);
                    if(max(test)<base){z=candidate;r=test;accepted=true;break;}
                }
                if(!accepted)throw new ArithmeticException("Ньютон ДАУ не уменьшает невязку");
            }
            if(max(r)>tolerance)throw new ArithmeticException("ДАУ: не достигнута точность невязки");
            y=z;
        }
        return new Вектор(y);
    }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор backwardEuler(ВекторноеПоле equations,int differentialCount,double t0,double t1,Вектор initial,int steps,double tolerance,int iterations){return неявный_эйлер(equations,differentialCount,t0,t1,initial,steps,tolerance,iterations);}
    private static double[] eval(ВекторноеПоле f,double t,double[] y){Вектор v=f.вычислить(t,new Вектор(y));if(v==null||v.размер()!=y.length)throw new IllegalArgumentException("Размер правой части ДАУ");double[] a=v.данные();for(double x:a)finite(x);return a;}
    private static double[] residual(ВекторноеПоле f,double t,double[] z,double[] old,double h,int n){double[] r=eval(f,t,z);for(int i=0;i<n;i++)r[i]=finite(z[i]-old[i]-h*r[i]);return r;}
    private static double max(double[] a){return иркут.наука.внутреннее.Ядро.maxAbs(a); }
    private static double finite(double a){if(!Double.isFinite(a))throw new ArithmeticException("Неконечное состояние ДАУ");return a;}
}
