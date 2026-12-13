package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class КинетикаФермента {
    private КинетикаФермента() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double скорость(double substrate, double maximum, double michaelis) {
        finite(substrate,maximum,michaelis);require(substrate>=0&&maximum>=0&&michaelis>0);return result(maximum*(substrate==0?0:1/(1+michaelis/substrate)));
    }
    public static double rate(double substrate, double maximum, double michaelis) { return скорость(substrate, maximum, michaelis); }
    public static double концентрация(double initial, double maximum, double michaelis, double time) {
        finite(initial,maximum,michaelis,time);require(initial>=0&&maximum>=0&&michaelis>0&&time>=0);if(initial==0||maximum==0||time==0)return initial;double a=result(maximum*time),lo=-Math.min(1500,a/michaelis),hi=0;for(int k=0;k<100;k++){double z=(lo+hi)*.5,f=initial*Math.expm1(z)+michaelis*z+a;if(f>0)hi=z;else lo=z;}double z=(lo+hi)*.5;return result(z>-700?initial*Math.exp(z):Math.exp(Math.log(initial)+z));
    }
    public static double concentration(double initial, double maximum, double michaelis, double time) { return концентрация(initial, maximum, michaelis, time); }

}
