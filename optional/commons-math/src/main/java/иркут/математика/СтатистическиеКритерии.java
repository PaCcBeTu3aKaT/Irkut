package иркут.математика;

import org.apache.commons.math3.stat.inference.TTest;
import org.apache.commons.math3.stat.inference.ChiSquareTest;
import org.apache.commons.math3.stat.inference.MannWhitneyUTest;
import org.apache.commons.math3.stat.regression.SimpleRegression;

public final class СтатистическиеКритерии {
    private СтатистическиеКритерии(){}
    public static double t_одна_выборка(double среднее,double[] x){return new TTest().tTest(среднее,x);}
    public static double t_уэлча(double[] x,double[] y){return new TTest().tTest(x,y);}
    public static double t_парный(double[] x,double[] y){return new TTest().pairedTTest(x,y);}
    public static double хи_квадрат(double[] ожидаемое,long[] наблюдаемое){return new ChiSquareTest().chiSquareTest(ожидаемое,наблюдаемое);}
    public static double манна_уитни(double[] x,double[] y){return new MannWhitneyUTest().mannWhitneyUTest(x,y);}
    public static double[] регрессия(double[] x,double[] y){if(x.length!=y.length||x.length<3)throw new IllegalArgumentException("Не менее трёх пар");SimpleRegression r=new SimpleRegression(true);for(int i=0;i<x.length;i++){if(!Double.isFinite(x[i])||!Double.isFinite(y[i]))throw new IllegalArgumentException("Неконечное наблюдение");r.addData(x[i],y[i]);}return new double[]{r.getIntercept(),r.getSlope(),r.getRSquare(),r.getSlopeStdErr()};}

    public static double tOneSample(double среднее, double[] x){return t_одна_выборка(среднее,x);}
    public static double tWelch(double[] x, double[] y){return t_уэлча(x,y);}
    public static double tPaired(double[] x, double[] y){return t_парный(x,y);}
    public static double chi2(double[] ожидаемое, long[] наблюдаемое){return хи_квадрат(ожидаемое,наблюдаемое);}
    public static double mannWhitney(double[] x, double[] y){return манна_уитни(x,y);}
    public static double[] regression(double[] x, double[] y){return регрессия(x,y);}
}
