package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ЭффектКомптона {
    private ЭффектКомптона() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    public static double энергия_фотона(double energyEv, double angle) {
        finite(energyEv,angle);require(energyEv>=0&&angle>=0&&angle<=Math.PI);double s=Math.sin(angle/2);return energyEv/(1+energyEv/510998.95*2*s*s);
    }
    public static double scatteredEnergy(double energyEv, double angle) { return энергия_фотона(energyEv, angle); }

    public static double длина_волны(double initial, double angle) {
        finite(initial,angle);require(initial>0&&angle>=0&&angle<=Math.PI);double s=Math.sin(angle/2);return initial+2*2.42631023538e-12*s*s;
    }
    public static double wavelength(double initial, double angle) { return длина_волны(initial, angle); }

}
