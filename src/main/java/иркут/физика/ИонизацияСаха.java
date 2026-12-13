package иркут.физика;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ИонизацияСаха {
    private ИонизацияСаха() {}

    public static double доля(double density, double temperature, double ionizationEnergy, double degeneracyRatio) { if(!(density>0&&temperature>0&&ionizationEnergy>=0&&degeneracyRatio>0&&Double.isFinite(density)&&Double.isFinite(temperature)&&Double.isFinite(ionizationEnergy)&&Double.isFinite(degeneracyRatio)))throw new IllegalArgumentException();double k=1.380649e-23,h=6.62607015e-34,me=9.1093837139e-31;double log=Math.log(2)+Math.log(degeneracyRatio)+1.5*(Math.log(2*Math.PI*me*k)+Math.log(temperature)-2*Math.log(h))-ionizationEnergy/(k*temperature)-Math.log(density);if(log>40)return 1;if(log< -40)return Math.exp(log/2);double q=Math.exp(log);return 2/(1+Math.sqrt(1+4/q)); }
    public static double fraction(double density, double temperature, double ionizationEnergy, double degeneracyRatio) { return доля(density, temperature, ionizationEnergy, degeneracyRatio); }
}
