package иркут.математика;

import org.apache.commons.math3.special.Gamma;
import org.apache.commons.math3.special.Beta;
import org.apache.commons.math3.special.Erf;
public final class СпециальныеФункции {
    private СпециальныеФункции(){}
    public static double гамма(double x){return Gamma.gamma(x);}
    public static double логарифм_гаммы(double x){return Gamma.logGamma(x);}
    public static double бета(double a,double b){return Math.exp(Beta.logBeta(a,b));}
    public static double функция_ошибок(double x){return Erf.erf(x);}

    public static double gamma(double x){return гамма(x);}
    public static double logGamma(double x){return логарифм_гаммы(x);}
    public static double beta(double a, double b){return бета(a,b);}
    public static double erf(double x){return функция_ошибок(x);}
}
