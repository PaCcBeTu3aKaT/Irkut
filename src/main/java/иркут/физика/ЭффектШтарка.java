package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ЭффектШтарка {
    private ЭффектШтарка() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    public static double сдвиг(double dipoleProjection, double polarizability, double field) {
        finite(dipoleProjection,polarizability,field);return -dipoleProjection*field-.5*polarizability*field*field;
    }
    public static double shift(double dipoleProjection, double polarizability, double field) { return сдвиг(dipoleProjection, polarizability, field); }

}
