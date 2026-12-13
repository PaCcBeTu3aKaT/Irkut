package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class ГеометрияКривых {
    private ГеометрияКривых() {}

    public static double curvature(Вектор velocity, Вектор acceleration) { if(velocity.size()!=3||acceleration.size()!=3)throw new IllegalArgumentException();double[] v=velocity.data(),a=acceleration.data();double n=velocity.norm();if(!(n>0&&Double.isFinite(n)))throw new IllegalArgumentException();double x=v[0]/n,y=v[1]/n,z=v[2]/n;return Math.hypot(Math.hypot(y*a[2]-z*a[1],z*a[0]-x*a[2]),x*a[1]-y*a[0])/n/n; }
    public static double кривизна(Вектор velocity, Вектор acceleration) { return curvature(velocity, acceleration); }
}
