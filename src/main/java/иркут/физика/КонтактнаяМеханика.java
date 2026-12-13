package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class КонтактнаяМеханика {

    private КонтактнаяМеханика() {}

    public static double герц(double overlap, double radius, double modulus) {
        Физика.конечное(overlap);Физика.положительное(radius);Физика.положительное(modulus);return overlap<=0?0:Физика.конечное(4.0/3*modulus*Math.sqrt(radius)*Math.pow(overlap,1.5));
    }
    public static double hertz(double overlap, double radius, double modulus) { return герц(overlap, radius, modulus); }
    public static double эффективный_модуль(double e1, double nu1, double e2, double nu2) {
        Физика.положительное(e1);Физика.положительное(e2);if(!(nu1>-1&&nu1<.5&&nu2>-1&&nu2<.5))throw new IllegalArgumentException("Коэффициент Пуассона");return Физика.положительное(1/((1-nu1*nu1)/e1+(1-nu2*nu2)/e2));
    }
    public static double effectiveModulus(double e1, double nu1, double e2, double nu2) { return эффективный_модуль(e1, nu1, e2, nu2); }
    public static double энергия(double overlap, double radius, double modulus) {
        double f=hertz(overlap,radius,modulus);return overlap<=0?0:Физика.конечное(.4*f*overlap);
    }
    public static double energy(double overlap, double radius, double modulus) { return энергия(overlap, radius, modulus); }
}
