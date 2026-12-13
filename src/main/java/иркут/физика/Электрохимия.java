package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class Электрохимия {
    private Электрохимия() {}

    public static double ток_батлера_фольмера(double exchange, double alpha, double dimensionlessOverpotential) { Ядро.finite(exchange,alpha,dimensionlessOverpotential);Ядро.require(exchange>0&&alpha>0&&alpha<1);double x=dimensionlessOverpotential;if(x==0)return 0;double log=Math.log(exchange)+(x>0?alpha*x:-(1-alpha)*x)+Math.log(-Math.expm1(-Math.abs(x)));return Math.copySign(Math.exp(log),x); }
    public static double butlerVolmer(double exchange, double alpha, double dimensionlessOverpotential) { return ток_батлера_фольмера(exchange, alpha, dimensionlessOverpotential); }
    public static double перенапряжение(double exchange, double alpha, double current, double tol) { Ядро.finite(exchange,alpha,current,tol);Ядро.require(exchange>0&&alpha>0&&alpha<1&&tol>0);if(current==0)return 0;double lo=0,hi=0;if(current>0){hi=1;while(butlerVolmer(exchange,alpha,hi)<current){hi*=2;if(!Double.isFinite(hi))throw new ArithmeticException();}}else{lo=-1;while(butlerVolmer(exchange,alpha,lo)>current){lo*=2;if(!Double.isFinite(lo))throw new ArithmeticException();}}for(int i=0;i<2048;i++){double mid=lo/2+hi/2;if(hi-lo<=tol||mid==lo||mid==hi)return mid;if(butlerVolmer(exchange,alpha,mid)<current)lo=mid;else hi=mid;}throw new ArithmeticException("Лимит"); }
    public static double overpotential(double exchange, double alpha, double current, double tol) { return перенапряжение(exchange, alpha, current, tol); }
}
