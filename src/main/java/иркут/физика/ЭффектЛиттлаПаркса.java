package иркут.физика;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
public final class ЭффектЛиттлаПаркса {
    private ЭффектЛиттлаПаркса(){}
    public static double сдвиг(double fluxRatio, double coherence, double radius){Ядро.require(coherence>=0&&radius>0);Ядро.finite(fluxRatio,coherence,radius);double q=coherence/radius*Math.IEEEremainder(fluxRatio,1);return q*q;}
    public static double shift(double fluxRatio, double coherence, double radius){return сдвиг(fluxRatio, coherence, radius);}
}
