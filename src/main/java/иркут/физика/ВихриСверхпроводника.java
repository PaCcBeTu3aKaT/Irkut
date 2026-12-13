package иркут.физика;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
public final class ВихриСверхпроводника {
    private ВихриСверхпроводника(){}
    public static double фаза(Вектор phase){Ядро.finite(phase.data());Ядро.require(phase.size()>=3);double s=0;for(int i=0;i<phase.size();i++){double d=Math.IEEEremainder(phase.get((i+1)%phase.size()),2*Math.PI)-Math.IEEEremainder(phase.get(i),2*Math.PI);d=Math.IEEEremainder(d,2*Math.PI);if(Math.abs(Math.abs(d)-Math.PI)<1e-12)throw new IllegalArgumentException("Неоднозначная фаза");s+=d;}return Math.rint(s/(2*Math.PI));}
    public static double winding(Вектор phase){return фаза(phase);}
}
