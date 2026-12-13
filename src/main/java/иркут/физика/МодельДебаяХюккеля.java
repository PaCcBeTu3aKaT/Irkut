package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class МодельДебаяХюккеля {
    private МодельДебаяХюккеля() {}

    public static double длина_экранирования(double temperature, double permittivity, Вектор density, Вектор charge) { Ядро.finite(temperature,permittivity);Ядро.require(temperature>0&&permittivity>0&&density.size()==charge.size());double sum=0;for(int i=0;i<density.size();i++){double n=density.get(i),q=charge.get(i);Ядро.require(n>=0&&Double.isFinite(n)&&Double.isFinite(q));sum+=n*q*q;}Ядро.require(sum>0&&Double.isFinite(sum));return Math.sqrt(permittivity*1.380649e-23*temperature/sum); }
    public static double screeningLength(double temperature, double permittivity, Вектор density, Вектор charge) { return длина_экранирования(temperature, permittivity, density, charge); }
    public static double потенциал(double charge, double permittivity, double distance, double screening) { Ядро.finite(charge,permittivity,distance,screening);Ядро.require(permittivity>0&&distance>0&&screening>0);return charge/(4*Math.PI*permittivity)/distance*Math.exp(-distance/screening); }
    public static double potential(double charge, double permittivity, double distance, double screening) { return потенциал(charge, permittivity, distance, screening); }
}
