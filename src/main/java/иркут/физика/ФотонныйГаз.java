package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ФотонныйГаз {
    private ФотонныйГаз() {}

    public static double плотность_энергии(double temperature) {
        if(!(temperature>=0&&Double.isFinite(temperature)))throw new IllegalArgumentException();return Math.PI*Math.PI/15*Math.pow(Физика.kB*temperature,4)/(Math.pow(Физика.hbar,3)*Math.pow(Физика.c,3));
    }
    public static double energyDensity(double temperature) { return плотность_энергии(temperature); }
    public static double давление(double temperature) {
        return energyDensity(temperature)/3;
    }
    public static double pressure(double temperature) { return давление(temperature); }
}
