package иркут.математика;

public final class УравненияСЗапаздыванием {
    private УравненияСЗапаздыванием() {}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор рунге_кутта(ПолеСЗапаздыванием f,ИсторияВектора history,double t0,double t1,double delay,int steps){
        if(f==null||history==null||!Double.isFinite(t0)||!Double.isFinite(t1)||t1<t0||!(delay>0&&Double.isFinite(delay))||steps<1)throw new IllegalArgumentException("Параметры уравнения с запаздыванием");
        Вектор initial=history.вычислить(t0);if(initial==null)throw new IllegalArgumentException("История");
        int n=initial.размер();check(initial,n);
        if(t1==t0)return initial;
        double h=(t1-t0)/steps;
        if(!(h>0&&h<=delay&&Double.isFinite(h)&&t0+h>t0)||!Double.isFinite(t0-delay))throw new IllegalArgumentException("Требуется 0 < шаг <= запаздывание");
        Вектор[] values=new Вектор[Math.addExact(steps,1)];values[0]=initial;
        for(int i=0;i<steps;i++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            double t=t0+i*h;Вектор y=values[i];
            Вектор k1=check(f.вычислить(t,y,previous(history,values,n,t0,h,i,t-delay)),n);
            Вектор lagMid=previous(history,values,n,t0,h,i,t+h/2-delay);
            Вектор k2=check(f.вычислить(t+h/2,check(y.add(k1.mul(h/2)),n),lagMid),n);
            Вектор k3=check(f.вычислить(t+h/2,check(y.add(k2.mul(h/2)),n),lagMid),n);
            Вектор k4=check(f.вычислить(t+h,check(y.add(k3.mul(h)),n),previous(history,values,n,t0,h,i,t+h-delay)),n);
            values[i+1]=check(y.add(k1.add(k2.mul(2)).add(k3.mul(2)).add(k4).mul(h/6)),n);
        }
        return values[steps];
    }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор rk4(ПолеСЗапаздыванием f,ИсторияВектора history,double t0,double t1,double delay,int steps){return рунге_кутта(f,history,t0,t1,delay,steps);}
    private static Вектор previous(ИсторияВектора history,Вектор[] v,int n,double t0,double h,int last,double t){
        if(t<t0)return check(history.вычислить(t),n);
        double q=(t-t0)/h;
        if(q>=last)return v[last];
        int i=(int)Math.floor(q);double a=q-i;
        return check(v[i].mul(1-a).add(v[i+1].mul(a)),n);
    }
    private static Вектор check(Вектор v,int n){if(v==null||v.размер()!=n)throw new IllegalArgumentException("Размер вектора");for(double x:v.данные())if(!Double.isFinite(x))throw new ArithmeticException("Неконечное состояние");return v;}
}
