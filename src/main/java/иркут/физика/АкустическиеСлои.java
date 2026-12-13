package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class АкустическиеСлои {
    private АкустическиеСлои() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double отражение(double incidentZ, double layerZ, double loadZ, double phase) {
        finite(incidentZ,layerZ,loadZ,phase);require(incidentZ>0&&layerZ>0&&loadZ>0);double s=Math.sin(phase),c=Math.cos(phase);double scale=Math.max(incidentZ,Math.max(layerZ,loadZ));double a=incidentZ/scale,b=layerZ/scale,d=loadZ/scale;double num=Math.hypot(b*(d-a)*c,(b*b-a*d)*s),den=Math.hypot(b*(d+a)*c,(b*b+a*d)*s);require(den>0);return result(Math.pow(num/den,2));
    }
    public static double reflectance(double incidentZ, double layerZ, double loadZ, double phase) { return отражение(incidentZ, layerZ, loadZ, phase); }

}
