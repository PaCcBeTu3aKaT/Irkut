package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class Спектроскопия {
    private Спектроскопия() {}
    private static void require(boolean ok){иркут.наука.внутреннее.Ядро.require(ok);}
    private static void finite(double... a){иркут.наука.внутреннее.Ядро.finite(a);}

    public static double гауссов_профиль(double offset, double sigma) { finite(offset,sigma);require(sigma>0);return Math.exp(-.5*Math.pow(offset/sigma,2))/Math.sqrt(2*Math.PI)/sigma; }
    public static double gaussian(double offset, double sigma) { return гауссов_профиль(offset, sigma); }
    public static double лоренцев_профиль(double offset, double gamma) { finite(offset,gamma);require(gamma>0);double z=gamma/Math.hypot(offset,gamma);return z*z/Math.PI/gamma; }
    public static double lorentzian(double offset, double gamma) { return лоренцев_профиль(offset, gamma); }
    public static double профиль_фойгта(double offset, double sigma, double gamma, int order) { finite(offset,sigma,gamma);require(sigma>0&&gamma>0&&order>=16);return КвадратураКленшоуКёртиса.integrate(t->gaussian(offset-gamma*Math.tan(t),sigma)/Math.PI,-Math.PI/2,Math.PI/2,order); }
    public static double voigt(double offset, double sigma, double gamma, int order) { return профиль_фойгта(offset, sigma, gamma, order); }
}
