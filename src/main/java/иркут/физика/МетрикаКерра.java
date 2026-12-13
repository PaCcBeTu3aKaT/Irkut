package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class МетрикаКерра {
    private МетрикаКерра() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица metric(double mass, double spin, double radius, double theta) { if(!(mass>0&&Math.abs(spin)<=mass&&radius>mass+Math.sqrt((mass-spin)*(mass+spin))&&theta>0&&theta<Math.PI&&Double.isFinite(radius)))throw new IllegalArgumentException();double s=Math.sin(theta),q=radius*radius+spin*spin*Math.cos(theta)*Math.cos(theta),d=radius*radius-2*mass*radius+spin*spin,z=2*mass*radius/q;double t=-z*spin*s*s;return new Матрица(4,4,new double[]{z-1,0,0,t,0,q/d,0,0,0,0,q,0,t,0,0,(radius*radius+spin*spin+z*spin*spin*s*s)*s*s}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица метрика(double mass, double spin, double radius, double theta) { return metric(mass, spin, radius, theta); }
}
