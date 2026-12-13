package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class ФермиГаз {
    private ФермиГаз() {}


    public static double волновое_число_ферми(double density, double degeneracy) {
        Физика.положительное(density);Физика.положительное(degeneracy);return Math.exp((Math.log(6*Math.PI*Math.PI)+Math.log(density)-Math.log(degeneracy))/3);
    }
    public static double fermiWaveNumber(double density, double degeneracy) { return волновое_число_ферми(density, degeneracy); }

    public static double энергия_ферми(double density, double mass, double degeneracy) {
        Физика.положительное(mass);double p=Физика.hbar*волновое_число_ферми(density,degeneracy);return Физика.конечное(.5*p/mass*p);
    }
    public static double fermiEnergy(double density, double mass, double degeneracy) { return энергия_ферми(density, mass, degeneracy); }

    public static double давление(double density, double mass, double degeneracy) {
        return Физика.конечное(.4*density*энергия_ферми(density,mass,degeneracy));
    }
    public static double pressure(double density, double mass, double degeneracy) { return давление(density, mass, degeneracy); }

    public static double температура_ферми(double density, double mass, double degeneracy) {
        return энергия_ферми(density,mass,degeneracy)/Физика.kB;
    }
    public static double fermiTemperature(double density, double mass, double degeneracy) { return температура_ферми(density, mass, degeneracy); }

    private static double logFactor(double mass,double temperature,double degeneracy){Физика.положительное(mass);Физика.положительное(temperature);Физика.положительное(degeneracy);return Math.log(degeneracy)-Math.log(4*Math.PI*Math.PI)+1.5*(Math.log(2)+Math.log(mass)+Math.log(Физика.kB)+Math.log(temperature)-2*Math.log(Физика.hbar));}
    private static double logIntegral(double eta,int power){if(!Double.isFinite(eta))throw new IllegalArgumentException("Химический потенциал");DoubleUnaryOperator f=t->{double x=t*t,z=x-eta,a;if(eta<0)a=Math.exp(-x)/(1+Math.exp(-z));else if(z>0){double q=Math.exp(-z);a=q/(1+q);}else a=1/(1+Math.exp(z));return 2*(power==1?x:x*x)*a;};double end=Math.sqrt(Math.max(0,eta)+60),middle=Math.sqrt(Math.max(0,eta-32));double sum=КвадратураКронрода.integrate(f,0,middle,1e-11,1e-11,10000)+КвадратураКронрода.integrate(f,middle,end,1e-11,1e-11,10000);return Math.log(Физика.положительное(sum))+Math.min(0,eta);}


    public static double плотность_конечная_температура(double mass, double temperature, double degeneracy, double chemicalPotential) {
        double log=logFactor(mass,temperature,degeneracy),eta=Физика.конечное(chemicalPotential)/(Физика.kB*temperature);return Физика.конечное(Math.exp(log+logIntegral(eta,1)));
    }
    public static double thermalDensity(double mass, double temperature, double degeneracy, double chemicalPotential) { return плотность_конечная_температура(mass, temperature, degeneracy, chemicalPotential); }

    public static double давление_конечная_температура(double mass, double temperature, double degeneracy, double chemicalPotential) {
        double log=logFactor(mass,temperature,degeneracy),eta=Физика.конечное(chemicalPotential)/(Физика.kB*temperature);return Физика.конечное(Math.exp(log+logIntegral(eta,2)+Math.log(2.0/3)+Math.log(Физика.kB)+Math.log(temperature)));
    }
    public static double thermalPressure(double mass, double temperature, double degeneracy, double chemicalPotential) { return давление_конечная_температура(mass, temperature, degeneracy, chemicalPotential); }

    public static double химический_потенциал(double density, double mass, double temperature, double degeneracy) {
        Физика.положительное(density);double target=Math.log(density)-logFactor(mass,temperature,degeneracy),lo=Math.min(-1,target-4),hi=Math.max(1,Math.exp((target+Math.log(1.5))*2/3)+4);if(!Double.isFinite(hi))throw new ArithmeticException("Диапазон");while(logIntegral(hi,1)<target){hi*=2;Физика.конечное(hi);}for(int i=0;i<256;i++){double m=.5*lo+.5*hi,q=logIntegral(m,1);if(Math.abs(q-target)<1e-10||m==lo||m==hi)return Физика.конечное(m*Физика.kB*temperature);if(q<target)lo=m;else hi=m;}throw new ArithmeticException("Потенциал Ферми");
    }
    public static double chemicalPotential(double density, double mass, double temperature, double degeneracy) { return химический_потенциал(density, mass, temperature, degeneracy); }
}
