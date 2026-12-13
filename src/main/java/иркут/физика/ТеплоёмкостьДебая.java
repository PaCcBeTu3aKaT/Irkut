package иркут.физика;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ТеплоёмкостьДебая {
    private ТеплоёмкостьДебая() {}

    public static double мольная(double temperature, double theta) { if(!(temperature>=0&&theta>0&&Double.isFinite(temperature+theta)))throw new IllegalArgumentException();if(temperature==0)return 0;double y=theta/temperature;if(y<1e-4)return 3*8.31446261815324*(1-y*y/20);double hi=Math.min(y,60),h=hi/2048,s=0;for(int i=1;i<=2048;i++){double x=i*h,e=Math.exp(-x),v=x*x*x*x*e/Math.pow(-Math.expm1(-x),2);s+=(i==2048?1:i%2==0?2:4)*v;}return 9*8.31446261815324*Math.pow(temperature/theta,3)*s*h/3; }
    public static double molar(double temperature, double theta) { return мольная(temperature, theta); }
}
