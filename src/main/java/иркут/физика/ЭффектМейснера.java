package иркут.физика;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
public final class ЭффектМейснера {
    private ЭффектМейснера(){}
    public static double поле(double surface, double depth, double lambda){Ядро.require(depth>=0&&lambda>0);Ядро.finite(surface,depth,lambda);return surface*Math.exp(-depth/lambda);}
    public static double field(double surface, double depth, double lambda){return поле(surface, depth, lambda);}
}
