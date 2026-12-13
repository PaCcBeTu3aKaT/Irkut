package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ИнтерферометрМайкельсона {
    private ИнтерферометрМайкельсона() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    public static double интенсивность(double a, double b, double coherence, double pathDifference, double wavelength) {
        finite(a,b,coherence,pathDifference,wavelength);require(a>=0&&b>=0&&coherence>=0&&coherence<=1&&wavelength>0);return a+b+2*Math.sqrt(a)*Math.sqrt(b)*coherence*Math.cos(2*Math.PI*Math.IEEEremainder(pathDifference,wavelength)/wavelength);
    }
    public static double intensity(double a, double b, double coherence, double pathDifference, double wavelength) { return интенсивность(a, b, coherence, pathDifference, wavelength); }

    public static double видность(double a, double b, double coherence) {
        finite(a,b,coherence);require(a>=0&&b>=0&&(a>0||b>0)&&coherence>=0&&coherence<=1);double s=Math.max(a,b);return 2*Math.sqrt(a/s)*Math.sqrt(b/s)*coherence/(a/s+b/s);
    }
    public static double visibility(double a, double b, double coherence) { return видность(a, b, coherence); }

}
