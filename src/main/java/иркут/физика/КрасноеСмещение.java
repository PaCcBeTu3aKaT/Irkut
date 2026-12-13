package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class КрасноеСмещение {
    private КрасноеСмещение() {}

    public static double ratio(Вектор momentum, Вектор emitter, Вектор observer) { if(momentum.size()!=4||emitter.size()!=4||observer.size()!=4)throw new IllegalArgumentException();double a=0,b=0;for(int i=0;i<4;i++){a-=momentum.get(i)*emitter.get(i);b-=momentum.get(i)*observer.get(i);}if(!(a>0&&b>0&&Double.isFinite(a+b)))throw new IllegalArgumentException();return b/a; }
    public static double отношение(Вектор momentum, Вектор emitter, Вектор observer) { return ratio(momentum, emitter, observer); }
}
