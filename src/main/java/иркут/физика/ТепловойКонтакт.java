package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ТепловойКонтакт {
    private ТепловойКонтакт() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(double t1, double t2, double c1, double c2, double conductance, double time) {
        finite(t1,t2,c1,c2,conductance,time);require(t1>=0&&t2>=0&&c1>0&&c2>0&&conductance>=0&&time>=0);double w=c1>=c2?1/(1+c2/c1):(c1/c2)/(1+c1/c2);double q=conductance==0||time==0?0:-Math.expm1(-Math.exp(Math.log(conductance)+Math.log(time)-Math.log(Math.min(c1,c2))+Math.log1p(Math.min(c1,c2)/Math.max(c1,c2))));return new Вектор(new double[]{result(t1+(1-w)*q*(t2-t1)),result(t2+w*q*(t1-t2))});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(double t1, double t2, double c1, double c2, double conductance, double time) { return эволюция(t1, t2, c1, c2, conductance, time); }

}
