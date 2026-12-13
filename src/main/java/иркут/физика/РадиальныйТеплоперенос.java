package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class РадиальныйТеплоперенос {
    private РадиальныйТеплоперенос() {}

    public static double resistance(Вектор radii, Вектор conductivity, double length, boolean sphere) { if(radii.size()!=conductivity.size()+1)throw new IllegalArgumentException();if(!sphere)Физика.положительное(length);double s=0;for(int i=0;i<conductivity.size();i++){double a=Физика.положительное(radii.get(i)),b=Физика.положительное(radii.get(i+1)),k=Физика.положительное(conductivity.get(i));if(b<=a)throw new IllegalArgumentException();s+=sphere?(1/a-1/b)/(4*Math.PI*k):Math.log(b/a)/(2*Math.PI*k*length);}return s; }
    public static double сопротивление(Вектор radii, Вектор conductivity, double length, boolean sphere) { return resistance(radii, conductivity, length, sphere); }
}
