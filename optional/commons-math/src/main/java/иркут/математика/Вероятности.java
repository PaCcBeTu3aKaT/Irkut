package иркут.математика;
import org.apache.commons.math3.distribution.*;
public final class Вероятности {
    private Вероятности(){}
    public static double нормальная_плотность(double x,double среднее,double сигма){return new NormalDistribution(среднее,сигма).density(x);}
    public static double нормальная_вероятность(double x,double среднее,double сигма){return new NormalDistribution(среднее,сигма).cumulativeProbability(x);}
    public static double нормальный_квантиль(double p,double среднее,double сигма){return new NormalDistribution(среднее,сигма).inverseCumulativeProbability(p);}
    public static double биномиальная(int k,int n,double p){return new BinomialDistribution(n,p).probability(k);}
    public static double пуассон(int k,double lambda){return new PoissonDistribution(lambda).probability(k);}
    public static double экспоненциальная(double x,double среднее){return new ExponentialDistribution(среднее).cumulativeProbability(x);}
    public static double хи_квадрат(double x,double df){return new ChiSquaredDistribution(df).cumulativeProbability(x);}
    public static double стьюдент(double x,double df){return new TDistribution(df).cumulativeProbability(x);}
    public static double равномерная(double x,double a,double b){return new UniformRealDistribution(a,b).cumulativeProbability(x);}
    public static double гамма(double x,double форма,double масштаб){return new GammaDistribution(форма,масштаб).cumulativeProbability(x);}
    public static double бета(double x,double a,double b){return new BetaDistribution(a,b).cumulativeProbability(x);}
    public static double логнормальная(double x,double лог_среднее,double лог_сигма){return new LogNormalDistribution(лог_среднее,лог_сигма).cumulativeProbability(x);}
    public static double вейбулла(double x,double форма,double масштаб){return new WeibullDistribution(форма,масштаб).cumulativeProbability(x);}
    public static double фишера(double x,double df1,double df2){return new FDistribution(df1,df2).cumulativeProbability(x);}

    public static double normalPdf(double x, double среднее, double сигма){return нормальная_плотность(x,среднее,сигма);}
    public static double normalCdf(double x, double среднее, double сигма){return нормальная_вероятность(x,среднее,сигма);}
    public static double normalPpf(double p, double среднее, double сигма){return нормальный_квантиль(p,среднее,сигма);}
    public static double binomial(int k, int n, double p){return биномиальная(k,n,p);}
    public static double poisson(int k, double lambda){return пуассон(k,lambda);}
    public static double exponential(double x, double среднее){return экспоненциальная(x,среднее);}
    public static double chi2(double x, double df){return хи_квадрат(x,df);}
    public static double studentT(double x, double df){return стьюдент(x,df);}
    public static double uniform(double x, double a, double b){return равномерная(x,a,b);}
    public static double gamma(double x, double форма, double масштаб){return гамма(x,форма,масштаб);}
    public static double beta(double x, double a, double b){return бета(x,a,b);}
    public static double lognormal(double x, double лог_среднее, double лог_сигма){return логнормальная(x,лог_среднее,лог_сигма);}
    public static double weibull(double x, double форма, double масштаб){return вейбулла(x,форма,масштаб);}
    public static double fDist(double x, double df1, double df2){return фишера(x,df1,df2);}
}
