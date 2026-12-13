package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class КинетикаАдсорбции {
    private КинетикаАдсорбции() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    public static double покрытие(double initial, double adsorption, double desorption, double concentration, double time) {
        finite(initial,adsorption,desorption,concentration,time);require(initial>=0&&initial<=1&&adsorption>=0&&desorption>=0&&concentration>=0&&time>=0);double a=adsorption*concentration,b=a+desorption;return b==0?initial:initial*Math.exp(-b*time)+(a/b)*(-Math.expm1(-b*time));
    }
    public static double coverage(double initial, double adsorption, double desorption, double concentration, double time) { return покрытие(initial, adsorption, desorption, concentration, time); }

}
