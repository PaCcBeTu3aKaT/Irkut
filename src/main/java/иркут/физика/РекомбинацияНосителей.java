package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class РекомбинацияНосителей {
    private РекомбинацияНосителей() {}

    public static double density(double initial, double a, double b, double time) { Физика.неотрицательное(initial);Физика.неотрицательное(a);Физика.неотрицательное(b);Физика.неотрицательное(time);if(initial==0||time==0)return initial;double z=a*time,e=Math.exp(-z),t=a==0?time:-Math.expm1(-z)/a;if(b==0)return initial*e;double q=(b*t)*initial;if(Double.isFinite(q))return initial*e/(1+q);return e/(1/initial+b*t); }
    public static double плотность(double initial, double a, double b, double time) { return density(initial, a, b, time); }
}
