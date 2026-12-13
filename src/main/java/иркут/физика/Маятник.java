package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class Маятник {
    private Маятник() {}

    public static double период(double length, double gravity, double amplitude) {
        if(!(length>0&&gravity>0&&Math.abs(amplitude)<Math.PI))throw new IllegalArgumentException();double a=1,b=Math.cos(amplitude/2);for(int i=0;i<100;i++){double x=(a+b)/2,y=Math.sqrt(a*b);if(Math.abs(x-y)<=Math.ulp(x)*4)return 2*Math.PI*Math.sqrt(length/gravity)/x;a=x;b=y;}throw new ArithmeticException();
    }
    public static double period(double length, double gravity, double amplitude) { return период(length, gravity, amplitude); }
}
