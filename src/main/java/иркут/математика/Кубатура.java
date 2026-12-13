package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import java.util.function.ToDoubleFunction;

public final class Кубатура {
    private Кубатура() {}
    public static double симпсон(ToDoubleFunction<Вектор> f, Вектор lower, Вектор upper, int intervals, long maxEvaluations) {
        int d=lower.size();if(upper.size()!=d||intervals<2||intervals%2!=0||maxEvaluations<1)throw new IllegalArgumentException("Параметры квадратуры");
        long points=1, radix=(long)intervals+1;double[] lo=lower.data(),hi=upper.data(),h=new double[d],x=new double[d];double factor=1;
        for(int j=0;j<d;j++){if(!Double.isFinite(lo[j])||!Double.isFinite(hi[j]))throw new IllegalArgumentException("Неконечная граница");if(points>maxEvaluations/radix)throw new IllegalArgumentException("Лимит вычислений");points*=radix;h[j]=(hi[j]-lo[j])/intervals;if(!Double.isFinite(h[j]))throw new IllegalArgumentException("Шаг");factor*=h[j]/3;}
        if(!Double.isFinite(factor))throw new ArithmeticException("Переполнение масштаба");for(double step:h)if(step==0)return 0;
        double sum=0,c=0;
        for(long i=0;i<points;i++){if((i&1023)==0&&Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();long q=i;double w=factor;for(int j=0;j<d;j++){int k=(int)(q%radix);q/=radix;x[j]=k==intervals?hi[j]:lo[j]+k*h[j];w*=k==0||k==intervals?1:(k%2==0?2:4);}double term=w*f.applyAsDouble(new Вектор(x));if(!Double.isFinite(term))throw new ArithmeticException("Неконечное слагаемое");double y=term-c,t=sum+y;c=(t-sum)-y;sum=t;}
        if(!Double.isFinite(sum))throw new ArithmeticException("Переполнение интеграла");return sum;
    }
    public static double simpson(ToDoubleFunction<Вектор> f, Вектор lower, Вектор upper, int intervals, long maxEvaluations) { return симпсон(f, lower, upper, intervals, maxEvaluations); }
}
