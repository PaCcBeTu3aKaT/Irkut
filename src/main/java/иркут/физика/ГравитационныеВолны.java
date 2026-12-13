package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class ГравитационныеВолны {
    private ГравитационныеВолны() {}

    public static double luminosity(double m1, double m2, double separation) { Физика.положительное(m1);Физика.положительное(m2);Физика.положительное(separation);double total=m1+m2,eta=(m1/total)*(m2/total),u=Физика.G*total/separation/Физика.c/Физика.c;return 32./5*Math.pow(Физика.c,5)/Физика.G*eta*eta*Math.pow(u,5); }
    public static double мощность(double m1, double m2, double separation) { return luminosity(m1, m2, separation); }
}
