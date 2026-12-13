package иркут.математика;
import org.apache.commons.math3.analysis.interpolation.*;
public final class Интерполяция {
    private Интерполяция(){}
    public static double сплайн(double[] x,double[] y,double точка){return new SplineInterpolator().interpolate(x,y).value(точка);}
    public static double линейная(double[] x,double[] y,double точка){return new LinearInterpolator().interpolate(x,y).value(точка);}

    public static double spline(double[] x, double[] y, double точка){return сплайн(x,y,точка);}
    public static double linear(double[] x, double[] y, double точка){return линейная(x,y,точка);}
}
