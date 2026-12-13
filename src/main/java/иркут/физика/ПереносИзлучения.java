package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ПереносИзлучения {

    private ПереносИзлучения() {}

    public static double слой(double incident, double source, double opticalDepth) {
        Физика.неотрицательное(incident);Физика.неотрицательное(source);Физика.неотрицательное(opticalDepth);double a=-Math.expm1(-opticalDepth);return Физика.конечное(incident*Math.exp(-opticalDepth)+source*a);
    }
    public static double slab(double incident, double source, double opticalDepth) { return слой(incident, source, opticalDepth); }
    public static double луч(double incident, Вектор source, Вектор opticalDepth) {
        if(source.size()!=opticalDepth.size())throw new IllegalArgumentException("Размер");double i=Физика.неотрицательное(incident);for(int k=0;k<source.size();k++)i=slab(i,source.get(k),opticalDepth.get(k));return i;
    }
    public static double ray(double incident, Вектор source, Вектор opticalDepth) { return луч(incident, source, opticalDepth); }
}
