package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class ОртогональныеПолиномы {
    private ОртогональныеПолиномы() {}


    public static double лежандр(int n, double x) {
        if(n<0||!Double.isFinite(x))throw new IllegalArgumentException();double a=1,b=x;if(n==0)return a;for(int k=1;k<n;k++){double c=((2.0*k+1)*x*b-k*a)/(k+1);a=b;b=c;}return b;
    }
    public static double legendre(int n, double x) { return лежандр(n, x); }

    public static double эрмит(int n, double x) {
        if(n<0||!Double.isFinite(x))throw new IllegalArgumentException();double a=1,b=2*x;if(n==0)return a;for(int k=1;k<n;k++){double c=2*x*b-2.0*k*a;a=b;b=c;}return b;
    }
    public static double hermite(int n, double x) { return эрмит(n, x); }

    public static double лагерр(int n, double alpha, double x) {
        if(n<0||!(alpha>-1&&Double.isFinite(alpha)&&Double.isFinite(x)))throw new IllegalArgumentException();double a=1,b=1+alpha-x;if(n==0)return a;for(int k=1;k<n;k++){double c=((2.0*k+1+alpha-x)*b-(k+alpha)*a)/(k+1);a=b;b=c;}return b;
    }
    public static double laguerre(int n, double alpha, double x) { return лагерр(n, alpha, x); }
}
