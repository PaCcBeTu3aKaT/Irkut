package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class МагнитныеМатериалы {
    private МагнитныеМатериалы() {}
    private static void require(boolean ok){иркут.наука.внутреннее.Ядро.require(ok);}
    private static void finite(double... a){иркут.наука.внутреннее.Ядро.finite(a);}

    public static double ланжевен(double x) { finite(x);double a=Math.abs(x);if(a<1e-3)return x*(1.0/3-x*x/45+2*x*x*x*x/945);return 1/Math.tanh(x)-1/x; }
    public static double langevin(double x) { return ланжевен(x); }
    public static double намагниченность_вейса(double field, double reducedTemperature, double coupling, double tol, int max) { finite(field,reducedTemperature,coupling,tol);require(reducedTemperature>0&&coupling>=0&&tol>0&&max>0);double sign=field<0?-1:1,b=Math.abs(field);if(b==0&&coupling<=reducedTemperature)return 0;double l=0,h=1;for(int i=0;i<max;i++){double m=(l+h)/2,err=Math.tanh((b+coupling*m)/reducedTemperature)-m;if(err>0)l=m;else h=m;if(h-l<=tol)return sign*(h+l)/2;}throw new ArithmeticException("Лимит Вейса"); }
    public static double weiss(double field, double reducedTemperature, double coupling, double tol, int max) { return намагниченность_вейса(field, reducedTemperature, coupling, tol, max); }
}
