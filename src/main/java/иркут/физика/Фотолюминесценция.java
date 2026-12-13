package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class Фотолюминесценция {
    private Фотолюминесценция() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    public static double населённость(double initial, double generation, double radiative, double nonradiative, double time) {
        finite(initial,generation,radiative,nonradiative,time);require(initial>=0&&generation>=0&&radiative>=0&&nonradiative>=0&&time>=0);double k=radiative+nonradiative;return k==0?initial+generation*time:initial*Math.exp(-k*time)+generation*(-Math.expm1(-k*time))/k;
    }
    public static double population(double initial, double generation, double radiative, double nonradiative, double time) { return населённость(initial, generation, radiative, nonradiative, time); }

    public static double квантовый_выход(double radiative, double nonradiative) {
        finite(radiative,nonradiative);require(radiative>=0&&nonradiative>=0&&(radiative>0||nonradiative>0));double s=Math.max(radiative,nonradiative);return (radiative/s)/(radiative/s+nonradiative/s);
    }
    public static double yield(double radiative, double nonradiative) { return квантовый_выход(radiative, nonradiative); }

}
