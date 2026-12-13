package иркут.математика;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
public final class РасстояниеДженсенаШеннона {
    private РасстояниеДженсенаШеннона(){}
    public static double расстояние(Вектор p, Вектор q){Ядро.require(p.size()==q.size());double a=0,b=0,s=0;for(int i=0;i<p.size();i++){double x=p.get(i),y=q.get(i);Ядро.require(x>=0&&y>=0&&Double.isFinite(x+y));a+=x;b+=y;}Ядро.require(a>0&&b>0&&Double.isFinite(a+b));for(int i=0;i<p.size();i++){double x=p.get(i)/a,y=q.get(i)/b,m=.5*x+.5*y;if(x>0)s+=.5*x*Math.log(x/m);if(y>0)s+=.5*y*Math.log(y/m);}return Math.sqrt(Math.max(0,s));}
    public static double distance(Вектор p, Вектор q){return расстояние(p, q);}
}
