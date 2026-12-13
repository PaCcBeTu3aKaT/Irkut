package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class БозеГаз {
    private БозеГаз() {}
    private static final double ZETA32=2.6123753486854883,ZETA52=1.3414872572509172;

    public static double тепловая_длина(double mass, double temperature) {
        Физика.положительное(mass);Физика.положительное(temperature);return Физика.h/Math.sqrt(2*Math.PI*mass*Физика.kB*temperature);
    }
    public static double thermalWavelength(double mass, double temperature) { return тепловая_длина(mass, temperature); }

    public static double критическая_температура(double density, double mass, double degeneracy) {
        Физика.положительное(density);Физика.положительное(mass);Физика.положительное(degeneracy);return Физика.конечное(2*Math.PI*Физика.hbar*Физика.hbar/mass/Физика.kB*Math.pow(density/degeneracy/ZETA32,2.0/3));
    }
    public static double criticalTemperature(double density, double mass, double degeneracy) { return критическая_температура(density, mass, degeneracy); }

    public static double доля_конденсата(double temperature, double criticalTemperature) {
        if(!(temperature>=0&&Double.isFinite(temperature)))throw new IllegalArgumentException();Физика.положительное(criticalTemperature);return Math.max(0,1-Math.pow(temperature/criticalTemperature,1.5));
    }
    public static double condensateFraction(double temperature, double criticalTemperature) { return доля_конденсата(temperature, criticalTemperature); }

    public static double давление_насыщения(double mass, double temperature, double degeneracy) {
        Физика.положительное(degeneracy);double w=тепловая_длина(mass,temperature);return Физика.конечное(degeneracy*Физика.kB*temperature*ZETA52/w/w/w);
    }
    public static double saturatedPressure(double mass, double temperature, double degeneracy) { return давление_насыщения(mass, temperature, degeneracy); }

    private static double logBoseFactor(double mass,double temperature,double degeneracy){Физика.положительное(mass);Физика.положительное(temperature);Физика.положительное(degeneracy);return Math.log(degeneracy)-Math.log(4*Math.PI*Math.PI)+1.5*(Math.log(2)+Math.log(mass)+Math.log(Физика.kB)+Math.log(temperature)-2*Math.log(Физика.hbar));}
    private static double logBoseIntegral(double eta,int power){if(!(eta<=0&&Double.isFinite(eta)))throw new IllegalArgumentException("Потенциал Бозе");DoubleUnaryOperator f=t->{double x=t*t;if(x==0)return eta==0&&power==1?2:0;double den=-Math.expm1(eta-x);return 2*(power==1?x:x*x)*Math.exp(-x)/den;};double sum=КвадратураКронрода.integrate(f,0,Math.sqrt(60),1e-11,1e-11,10000);return Math.log(Физика.положительное(sum))+eta;}


    public static double тепловая_плотность(double mass, double temperature, double degeneracy, double chemicalPotential) {
        double eta=Физика.конечное(chemicalPotential)/(Физика.kB*temperature);return Физика.конечное(Math.exp(logBoseFactor(mass,temperature,degeneracy)+logBoseIntegral(eta,1)));
    }
    public static double thermalDensity(double mass, double temperature, double degeneracy, double chemicalPotential) { return тепловая_плотность(mass, temperature, degeneracy, chemicalPotential); }

    public static double тепловое_давление(double mass, double temperature, double degeneracy, double chemicalPotential) {
        double eta=Физика.конечное(chemicalPotential)/(Физика.kB*temperature);return Физика.конечное(Math.exp(logBoseFactor(mass,temperature,degeneracy)+logBoseIntegral(eta,2)+Math.log(2.0/3)+Math.log(Физика.kB)+Math.log(temperature)));
    }
    public static double thermalPressure(double mass, double temperature, double degeneracy, double chemicalPotential) { return тепловое_давление(mass, temperature, degeneracy, chemicalPotential); }

    public static double химический_потенциал(double density, double mass, double temperature, double degeneracy) {
        Физика.положительное(density);double target=Math.log(density)-logBoseFactor(mass,temperature,degeneracy);if(target>=logBoseIntegral(0,1))return 0;double lo=Math.min(-1,target-4),hi=0;for(int i=0;i<256;i++){double m=.5*lo+.5*hi,q=logBoseIntegral(m,1);if(Math.abs(q-target)<1e-10||m==lo||m==hi)return Физика.конечное(m*Физика.kB*temperature);if(q<target)lo=m;else hi=m;}throw new ArithmeticException("Потенциал Бозе");
    }
    public static double chemicalPotential(double density, double mass, double temperature, double degeneracy) { return химический_потенциал(density, mass, temperature, degeneracy); }
}
