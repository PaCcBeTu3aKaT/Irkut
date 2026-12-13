package иркут.физика;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
public final class ДжозефсоновскийКонтакт {
    private ДжозефсоновскийКонтакт(){}
    public static double ток(double critical, double phase){Ядро.require(critical>=0);Ядро.finite(critical,phase);return critical*Math.sin(phase);}
    public static double current(double critical, double phase){return ток(critical, phase);}
    public static double частота(double voltage){Ядро.finite(voltage);return 2*Физика.e*voltage/(2*Math.PI*Физика.hbar);}
    public static double frequency(double voltage){return частота(voltage);}
}
