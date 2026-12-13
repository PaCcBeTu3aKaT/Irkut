package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class УравнениеСтефана {
    private УравнениеСтефана() {}
    private static double logStefan(double x){if(x==0)return Double.NEGATIVE_INFINITY;double y=x*x;double i=Интегрирование.adaptive(s->Math.exp(-y*s*s),0,1,1e-12,100000);return Math.log(2)+2*Math.log(x)+y+Math.log(i);}
    public static double параметр_подобия(double stefan, double tol) { Ядро.finite(stefan,tol);Ядро.require(stefan>=0&&tol>0);if(stefan==0)return 0;double log=Math.log(stefan);double hi=1;while(logStefan(hi)<log)hi*=2;double lo=0;for(int i=0;i<256&&hi-lo>tol;i++){double mid=(lo+hi)/2;if(logStefan(mid)<log)lo=mid;else hi=mid;}return (lo+hi)/2; }
    public static double similarity(double stefan, double tol) { return параметр_подобия(stefan, tol); }
    public static double положение_границы(double stefan, double diffusivity, double time, double tol) { Ядро.finite(diffusivity,time);Ядро.require(diffusivity>0&&time>=0);return 2*similarity(stefan,tol)*Math.sqrt(diffusivity)*Math.sqrt(time); }
    public static double front(double stefan, double diffusivity, double time, double tol) { return положение_границы(stefan, diffusivity, time, tol); }
}
