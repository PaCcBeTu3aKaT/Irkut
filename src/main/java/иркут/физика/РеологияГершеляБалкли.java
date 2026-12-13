package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class РеологияГершеляБалкли {
    private РеологияГершеляБалкли() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    public static double напряжение(double rate, double yieldStress, double consistency, double exponent) {
        finite(rate,yieldStress,consistency,exponent);require(yieldStress>=0&&consistency>0&&exponent>0);return rate==0?0:Math.copySign(yieldStress+consistency*Math.pow(Math.abs(rate),exponent),rate);
    }
    public static double stress(double rate, double yieldStress, double consistency, double exponent) { return напряжение(rate, yieldStress, consistency, exponent); }

    public static double скорость_сдвига(double stress, double yieldStress, double consistency, double exponent) {
        finite(stress,yieldStress,consistency,exponent);require(yieldStress>=0&&consistency>0&&exponent>0);return Math.copySign(Math.pow(Math.max(0,Math.abs(stress)-yieldStress)/consistency,1/exponent),stress);
    }
    public static double shearRate(double stress, double yieldStress, double consistency, double exponent) { return скорость_сдвига(stress, yieldStress, consistency, exponent); }

}
