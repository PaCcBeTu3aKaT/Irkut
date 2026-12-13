package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ЭффектХолла {
    private ЭффектХолла() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    public static double коэффициент(double density, double charge) {
        finite(density,charge);require(density>0&&charge!=0);return 1/density/charge;
    }
    public static double coefficient(double density, double charge) { return коэффициент(density, charge); }

    public static double напряжение(double density, double charge, double current, double field, double thickness) {
        finite(current,field,thickness);require(thickness>0);return коэффициент(density,charge)*current*field/thickness;
    }
    public static double voltage(double density, double charge, double current, double field, double thickness) { return напряжение(density, charge, current, field, thickness); }

}
