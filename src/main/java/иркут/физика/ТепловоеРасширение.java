package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ТепловоеРасширение {
    private ТепловоеРасширение() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    public static double деформация(double coefficient, double deltaTemperature) {
        finite(coefficient,deltaTemperature);return coefficient*deltaTemperature;
    }
    public static double strain(double coefficient, double deltaTemperature) { return деформация(coefficient, deltaTemperature); }

    public static double напряжение(double modulus, double totalStrain, double coefficient, double deltaTemperature) {
        finite(modulus,totalStrain);require(modulus>0);return modulus*(totalStrain-деформация(coefficient,deltaTemperature));
    }
    public static double stress(double modulus, double totalStrain, double coefficient, double deltaTemperature) { return напряжение(modulus, totalStrain, coefficient, deltaTemperature); }

}
