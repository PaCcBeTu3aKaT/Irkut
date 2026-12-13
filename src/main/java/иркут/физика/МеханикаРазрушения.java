package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class МеханикаРазрушения {
    private МеханикаРазрушения() {}
    private static void require(boolean ok){иркут.наука.внутреннее.Ядро.require(ok);}
    private static void finite(double... a){иркут.наука.внутреннее.Ядро.finite(a);}

    public static double интенсивность(double stress, double crack, double geometry) { finite(stress,crack,geometry);require(crack>=0&&geometry>=0);return geometry*stress*Math.sqrt(Math.PI*crack); }
    public static double stressIntensity(double stress, double crack, double geometry) { return интенсивность(stress, crack, geometry); }
    public static double выделение_энергии(double k1, double k2, double k3, double young, double poisson, boolean planeStrain) { finite(k1,k2,k3,young,poisson);require(young>0&&poisson> -1&&poisson<.5);double compliance=(planeStrain?1-poisson*poisson:1)/young;return compliance*(k1*k1+k2*k2)+(1+poisson)*k3*k3/young; }
    public static double energyRelease(double k1, double k2, double k3, double young, double poisson, boolean planeStrain) { return выделение_энергии(k1, k2, k3, young, poisson, planeStrain); }
    public static double критическое_напряжение(double toughness, double crack, double geometry) { finite(toughness,crack,geometry);require(toughness>=0&&crack>0&&geometry>0);return toughness/(geometry*Math.sqrt(Math.PI*crack)); }
    public static double criticalStress(double toughness, double crack, double geometry) { return критическое_напряжение(toughness, crack, geometry); }
}
