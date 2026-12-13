package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class МембранныйПотенциал {
    private МембранныйПотенциал() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double нернст(double inside, double outside, int charge, double temperature) {
        finite(inside,outside,temperature);require(inside>0&&outside>0&&charge!=0&&temperature>0);return result((8.31446261815324/96485.33212331002)*temperature/charge*(Math.log(outside)-Math.log(inside)));
    }
    public static double nernst(double inside, double outside, int charge, double temperature) { return нернст(inside, outside, charge, temperature); }
    public static double гольдман(Вектор inside, Вектор outside, Вектор permeability, Вектор charge, double temperature) {
        int n=inside.size();require(outside.size()==n&&permeability.size()==n&&charge.size()==n&&temperature>0);finite(temperature);double a=0,b=0;for(int i=0;i<n;i++){double x=inside.get(i),y=outside.get(i),p=permeability.get(i),z=charge.get(i);finite(x,y,p,z);require(x>0&&y>0&&p>=0&&(z==1||z==-1));a+=p*(z==1?y:x);b+=p*(z==1?x:y);}require(a>0&&b>0);finite(a,b);return result((8.31446261815324/96485.33212331002)*temperature*(Math.log(a)-Math.log(b)));
    }
    public static double goldman(Вектор inside, Вектор outside, Вектор permeability, Вектор charge, double temperature) { return гольдман(inside, outside, permeability, charge, temperature); }

}
