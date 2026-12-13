package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ФазовоеРавновесие {
    private ФазовоеРавновесие() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    public static double доля_фазы(double composition, double low, double high) {
        finite(composition,low,high);require(low>=0&&high<=1&&low<high&&composition>=low&&composition<=high);return (composition-low)/(high-low);
    }
    public static double leverFraction(double composition, double low, double high) { return доля_фазы(composition, low, high); }

    public static double давление_насыщения(double referencePressure, double referenceTemperature, double temperature, double enthalpy) {
        finite(referencePressure,referenceTemperature,temperature,enthalpy);require(referencePressure>0&&referenceTemperature>0&&temperature>0&&enthalpy>=0);return Math.exp(Math.log(referencePressure)+enthalpy/8.31446261815324*(1/referenceTemperature-1/temperature));
    }
    public static double saturationPressure(double referencePressure, double referenceTemperature, double temperature, double enthalpy) { return давление_насыщения(referencePressure, referenceTemperature, temperature, enthalpy); }

}
