package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ИнтерполяцияЭрмита {
    private ИнтерполяцияЭрмита() {}

    public static double значение(double x0, double x1, double y0, double y1, double d0, double d1, double x) {
        double h=x1-x0;if(!(h>0&&Double.isFinite(h)))throw new IllegalArgumentException();double t=(x-x0)/h;return (2*t*t*t-3*t*t+1)*y0+(-2*t*t*t+3*t*t)*y1+(t*t*t-2*t*t+t)*h*d0+(t*t*t-t*t)*h*d1;
    }
    public static double evaluate(double x0, double x1, double y0, double y1, double d0, double d1, double x) { return значение(x0, x1, y0, y1, d0, d1, x); }
    public static double производная(double x0, double x1, double y0, double y1, double d0, double d1, double x) {
        double h=x1-x0;if(!(h>0&&Double.isFinite(h)))throw new IllegalArgumentException();double t=(x-x0)/h;return (6*t*t-6*t)*(y0-y1)/h+(3*t*t-4*t+1)*d0+(3*t*t-2*t)*d1;
    }
    public static double derivative(double x0, double x1, double y0, double y1, double d0, double d1, double x) { return производная(x0, x1, y0, y1, d0, d1, x); }
}
