package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ОптическиеРезонаторы {
    private ОптическиеРезонаторы() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    public static double пропускание(double reflectivity, double phase) {
        finite(reflectivity,phase);require(reflectivity>=0&&reflectivity<1);double s=Math.sin(phase/2),q=2*Math.sqrt(reflectivity)*s/(1-reflectivity);return 1/(1+q*q);
    }
    public static double transmission(double reflectivity, double phase) { return пропускание(reflectivity, phase); }

    public static double межмодовый_интервал(double length, double groupIndex) {
        finite(length,groupIndex);require(length>0&&groupIndex>0);return 299792458.0/2/length/groupIndex;
    }
    public static double freeSpectralRange(double length, double groupIndex) { return межмодовый_интервал(length, groupIndex); }

}
