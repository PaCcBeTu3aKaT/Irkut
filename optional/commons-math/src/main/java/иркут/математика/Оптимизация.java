package иркут.математика;
import java.util.function.DoubleUnaryOperator;
import org.apache.commons.math3.optim.*;
import org.apache.commons.math3.optim.univariate.*;
import org.apache.commons.math3.optim.nonlinear.scalar.GoalType;
public final class Оптимизация {
    private Оптимизация(){}
    public static double минимум(DoubleUnaryOperator f,double a,double b,double точность,int лимит){if(!(a<b&&точность>0&&лимит>0))throw new IllegalArgumentException();return new BrentOptimizer(1e-12,точность).optimize(new MaxEval(лимит),new UnivariateObjectiveFunction(f::applyAsDouble),GoalType.MINIMIZE,new SearchInterval(a,b)).getPoint();}

    public static double min(java.util.function.DoubleUnaryOperator f, double a, double b, double точность, int лимит){return минимум(f,a,b,точность,лимит);}
    public static double[] минимум_многомерный(java.util.function.ToDoubleFunction<double[]> f,double[] начало,double относительная,double абсолютная,int лимит){
        if(начало.length<1||начало.length>256||!(относительная>=2*Math.ulp(1.0)&&Double.isFinite(относительная)&&абсолютная>0&&Double.isFinite(абсолютная)&&лимит>0))throw new IllegalArgumentException("Параметры оптимизации");
        for(double v:начало)if(!Double.isFinite(v))throw new IllegalArgumentException("Неконечная начальная точка");
        var optimizer=new org.apache.commons.math3.optim.nonlinear.scalar.noderiv.PowellOptimizer(относительная,абсолютная);
        return optimizer.optimize(new MaxEval(лимит),new MaxIter(лимит),new InitialGuess(начало.clone()),GoalType.MINIMIZE,new org.apache.commons.math3.optim.nonlinear.scalar.ObjectiveFunction(x->{if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();double v=f.applyAsDouble(x.clone());if(!Double.isFinite(v))throw new ArithmeticException("Неконечное значение функции");return v;})).getPoint();
    }
    public static double[] minimize(java.util.function.ToDoubleFunction<double[]> f,double[] start,double rtol,double atol,int limit){return минимум_многомерный(f,start,rtol,atol,limit);}
}
