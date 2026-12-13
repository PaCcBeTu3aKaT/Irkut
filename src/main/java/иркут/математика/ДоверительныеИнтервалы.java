package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class ДоверительныеИнтервалы {
    private ДоверительныеИнтервалы() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор wilson(int successes, int trials, double z) { if(trials<1||successes<0||successes>trials||!(z>0&&Double.isFinite(z*z)))throw new IllegalArgumentException();double p=(double)successes/trials,a=z*z/trials,d=1+a,center=(p+a/2)/d,w=z/d*Math.sqrt((p*(1-p)+a/4)/trials);return new Вектор(new double[]{Math.max(0,center-w),Math.min(1,center+w)}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор уилсон(int successes, int trials, double z) { return wilson(successes, trials, z); }
}
