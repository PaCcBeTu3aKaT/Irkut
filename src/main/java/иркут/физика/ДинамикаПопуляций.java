package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ДинамикаПопуляций {
    private ДинамикаПопуляций() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор лотка_вольтерра(Вектор initial, double alpha, double beta, double delta, double gamma, double time, double tol) {
        if(initial.size()!=2||initial.get(0)<=0||initial.get(1)<=0||!(alpha>=0&&beta>=0&&delta>=0&&gamma>=0&&time>=0&&tol>0))throw new IllegalArgumentException();Вектор z=new Вектор(new double[]{Math.log(initial.get(0)),Math.log(initial.get(1))});Вектор q=АдаптивныеМетодыBDF.variableHistory((t,x)->new Вектор(new double[]{alpha-beta*Math.exp(x.get(1)),delta*Math.exp(x.get(0))-gamma}),0,time,z,.01,tol,tol,5,100000,20);return new Вектор(new double[]{Math.exp(q.get(0)),Math.exp(q.get(1))});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор lotkaVolterra(Вектор initial, double alpha, double beta, double delta, double gamma, double time, double tol) { return лотка_вольтерра(initial, alpha, beta, delta, gamma, time, tol); }
}
