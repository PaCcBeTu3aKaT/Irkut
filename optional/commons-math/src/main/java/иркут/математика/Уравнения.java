package иркут.математика;
import java.util.function.DoubleBinaryOperator;
import org.apache.commons.math3.ode.FirstOrderDifferentialEquations;
import org.apache.commons.math3.ode.nonstiff.DormandPrince853Integrator;
public final class Уравнения {
    private Уравнения(){}
    public interface ПраваяЧасть {void вычислить(double t,double[] y,double[] dy);}
    public static double[] оду(ПраваяЧасть f,double t0,double[] начальное,double t1,double minStep,double maxStep,double atol,double rtol,int лимит){if(!(minStep>0&&maxStep>=minStep&&atol>0&&rtol>0&&лимит>0)||начальное.length==0)throw new IllegalArgumentException();double[] y=начальное.clone();if(t0==t1)return y;DormandPrince853Integrator s=new DormandPrince853Integrator(minStep,maxStep,atol,rtol);s.setMaxEvaluations(лимит);s.integrate(new FirstOrderDifferentialEquations(){public int getDimension(){return y.length;}public void computeDerivatives(double t,double[] v,double[] d){f.вычислить(t,v,d);for(double x:d)if(!Double.isFinite(x))throw new ArithmeticException("Неконечная производная");}},t0,начальное.clone(),t1,y);return y;}
    public static double оду(DoubleBinaryOperator f,double t0,double y0,double t1){return оду((t,y,d)->d[0]=f.applyAsDouble(t,y[0]),t0,new double[]{y0},t1,1e-12,Math.max(1e-12,Math.abs(t1-t0)),1e-10,1e-10,100000)[0];}

    public static double[] ode(иркут.математика.Уравнения.ПраваяЧасть f, double t0, double[] начальное, double t1, double minStep, double maxStep, double atol, double rtol, int лимит){return оду(f,t0,начальное,t1,minStep,maxStep,atol,rtol,лимит);}
    public static double ode(java.util.function.DoubleBinaryOperator f, double t0, double y0, double t1){return оду(f,t0,y0,t1);}
}
