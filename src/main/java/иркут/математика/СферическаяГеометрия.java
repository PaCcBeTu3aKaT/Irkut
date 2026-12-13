package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class СферическаяГеометрия {
    private СферическаяГеометрия() {}

    public static double distance(double lat1, double lon1, double lat2, double lon2, double radius) { if(!(Math.abs(lat1)<=Math.PI/2&&Math.abs(lat2)<=Math.PI/2&&Double.isFinite(lon1)&&Double.isFinite(lon2)&&radius>0&&Double.isFinite(radius)))throw new IllegalArgumentException();double a=Math.sin((lat2-lat1)/2),b=Math.sin((Math.IEEEremainder(lon2,2*Math.PI)-Math.IEEEremainder(lon1,2*Math.PI))/2);double h=Math.max(0,Math.min(1,a*a+Math.cos(lat1)*Math.cos(lat2)*b*b));return 2*radius*Math.atan2(Math.sqrt(h),Math.sqrt(1-h)); }
    public static double расстояние(double lat1, double lon1, double lat2, double lon2, double radius) { return distance(lat1, lon1, lat2, lon2, radius); }
}
