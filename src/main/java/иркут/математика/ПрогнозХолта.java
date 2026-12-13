package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ПрогнозХолта {
    private ПрогнозХолта() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор прогноз(Вектор observations, double level, double trend, double alpha, double beta, int horizon) {
        finite(level,trend,alpha,beta);require(alpha>=0&&alpha<=1&&beta>=0&&beta<=1&&horizon>=1);for(double x:observations.data()){finite(x);double l=result(alpha*x+(1-alpha)*(level+trend));trend=result(beta*(l-level)+(1-beta)*trend);level=l;}double[] out=new double[horizon];for(int i=0;i<horizon;i++)out[i]=result(level+(i+1)*trend);return new Вектор(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор forecast(Вектор observations, double level, double trend, double alpha, double beta, int horizon) { return прогноз(observations, level, trend, alpha, beta, horizon); }

}
