package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class ПучкиГаусса {
    private ПучкиГаусса() {}


    public static double длина_рэлея(double waist, double wavelength) {
        Физика.положительное(waist);Физика.положительное(wavelength);return Физика.конечное(Math.PI*waist/wavelength*waist);
    }
    public static double rayleighRange(double waist, double wavelength) { return длина_рэлея(waist, wavelength); }

    public static double радиус(double waist, double wavelength, double z) {
        Физика.конечное(z);return Физика.конечное(waist*Math.hypot(1,z/длина_рэлея(waist,wavelength)));
    }
    public static double radius(double waist, double wavelength, double z) { return радиус(waist, wavelength, z); }

    public static double фаза_гуи(double waist, double wavelength, double z) {
        Физика.конечное(z);return Math.atan2(z,длина_рэлея(waist,wavelength));
    }
    public static double gouyPhase(double waist, double wavelength, double z) { return фаза_гуи(waist, wavelength, z); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор абсд(Вектор q, double a, double b, double c, double d) {
        if(q.size()!=2||!(q.get(1)>0)||!Double.isFinite(a)||!Double.isFinite(b)||!Double.isFinite(c)||!Double.isFinite(d)||Math.abs(a*d-b*c-1)>1e-10)throw new IllegalArgumentException("ABCD");double x=q.get(0),y=q.get(1),r=a*x+b,s=a*y,u=c*x+d,v=c*y,scale=Math.max(Math.abs(u),Math.abs(v));if(!(scale>0&&Double.isFinite(scale)))throw new ArithmeticException();u/=scale;v/=scale;r/=scale;s/=scale;double den=u*u+v*v;return new Вектор(new double[]{Физика.конечное((r*u+s*v)/den),Физика.конечное((s*u-r*v)/den)});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор abcd(Вектор q, double a, double b, double c, double d) { return абсд(q, a, b, c, d); }
}
