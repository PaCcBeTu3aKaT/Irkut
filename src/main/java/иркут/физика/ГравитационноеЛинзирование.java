package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class ГравитационноеЛинзирование {
    private ГравитационноеЛинзирование() {}

    public static double einsteinAngle(double mass, double dl, double ds, double dls) { Физика.положительное(mass);Физика.положительное(dl);Физика.положительное(ds);Физика.положительное(dls);return Math.sqrt(4*Физика.G*mass/Физика.c/Физика.c/dl*(dls/ds)); }
    public static double угол_эйнштейна(double mass, double dl, double ds, double dls) { return einsteinAngle(mass, dl, ds, dls); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор images(double beta, double thetaE) { Физика.конечное(beta);Физика.положительное(thetaE);double d=Math.hypot(beta,2*thetaE),a=(beta+Math.copySign(d,beta))/2,b=-thetaE*(thetaE/a);return beta>=0?new Вектор(new double[]{a,b}):new Вектор(new double[]{b,a}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор изображения(double beta, double thetaE) { return images(beta, thetaE); }
}
