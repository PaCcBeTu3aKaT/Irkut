package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class Электрокинетика {
    private Электрокинетика() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double подвижность(double permittivity, double zeta, double viscosity) {
        finite(permittivity,zeta,viscosity);require(permittivity>0&&viscosity>0);return result(-permittivity*zeta/viscosity);
    }
    public static double mobility(double permittivity, double zeta, double viscosity) { return подвижность(permittivity, zeta, viscosity); }
    public static double скорость(double permittivity, double zeta, double viscosity, double field) {
        finite(field);return result(mobility(permittivity,zeta,viscosity)*field);
    }
    public static double velocity(double permittivity, double zeta, double viscosity, double field) { return скорость(permittivity, zeta, viscosity, field); }

}
