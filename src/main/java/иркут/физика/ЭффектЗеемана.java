package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ЭффектЗеемана {
    private ЭффектЗеемана() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double ланде(double l, double s, double j) {
        finite(l,s,j);require(l>=0&&s>=0&&j>0&&j>=Math.abs(l-s)&&j<=l+s);return result(1+(j*(j+1)+s*(s+1)-l*(l+1))/(2*j*(j+1)));
    }
    public static double lande(double l, double s, double j) { return ланде(l, s, j); }
    public static double сдвиг(double g, double m, double field) {
        finite(g,m,field);return result(9.2740100783e-24*g*m*field);
    }
    public static double shift(double g, double m, double field) { return сдвиг(g, m, field); }

}
