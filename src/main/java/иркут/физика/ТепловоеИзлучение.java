package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ТепловоеИзлучение {
    private ТепловоеИзлучение() {}

    public static double планк_частота(double frequency, double temperature) { Физика.неотрицательное(frequency);Физика.неотрицательное(temperature);if(frequency==0||temperature==0)return 0;double x=(Физика.h/Физика.kB)*(frequency/temperature);if(!Double.isFinite(x))return 0;double logDen=x>50?x+Math.log1p(-Math.exp(-x)):x==0?Math.log(Физика.h/Физика.kB)+Math.log(frequency)-Math.log(temperature):Math.log(Math.expm1(x));double log=Math.log(2*Физика.h)-2*Math.log(Физика.c)+3*Math.log(frequency)-logDen;return Физика.конечное(Math.exp(log)); }
    public static double planckFrequency(double frequency, double temperature) { return планк_частота(frequency, temperature); }
    public static double вин(double temperature) { return Физика.конечное(Физика.h*Физика.c/(Физика.kB*4.965114231744276)/Физика.положительное(temperature)); }
    public static double wien(double temperature) { return вин(temperature); }
    public static double поток(double temperature, double emissivity) { Физика.неотрицательное(temperature);if(!(emissivity>=0&&emissivity<=1))throw new IllegalArgumentException("Излучательная способность");if(emissivity==0||temperature==0)return 0;return Физика.конечное(Math.exp(Math.log(Физика.sigma)+Math.log(emissivity)+4*Math.log(temperature))); }
    public static double flux(double temperature, double emissivity) { return поток(temperature, emissivity); }
}
