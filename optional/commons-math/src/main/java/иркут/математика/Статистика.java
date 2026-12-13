package иркут.математика;

import org.apache.commons.math3.stat.StatUtils;
import org.apache.commons.math3.stat.correlation.PearsonsCorrelation;
public final class Статистика {
    private Статистика(){}
    public static double среднее(double[] x){return StatUtils.mean(x);}
    public static double дисперсия(double[] x){return StatUtils.populationVariance(x);}
    public static double выборочная_дисперсия(double[] x){return StatUtils.variance(x);}
    public static double медиана(double[] x){return StatUtils.percentile(x,50);}
    public static double корреляция(double[] x,double[] y){return new PearsonsCorrelation().correlation(x,y);}

    public static double mean(double[] x){return среднее(x);}
    public static double variance(double[] x){return дисперсия(x);}
    public static double sampleVar(double[] x){return выборочная_дисперсия(x);}
    public static double median(double[] x){return медиана(x);}
    public static double corr(double[] x, double[] y){return корреляция(x,y);}
}
