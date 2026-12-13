package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class РаспределениеДирихле {
    private РаспределениеДирихле() {}
private static double lg(double z){if(z<.5)return Math.log(Math.PI)-Math.log(Math.sin(Math.PI*z))-lg(1-z);double[] p={676.5203681218851,-1259.1392167224028,771.3234287776531,-176.6150291621406,12.507343278686905,-.13857109526572012,9.984369578019572e-6,1.5056327351493116e-7};z--;double x=.99999999999980993;for(int i=0;i<p.length;i++)x+=p[i]/(z+i+1);double t=z+7.5;return .5*Math.log(2*Math.PI)+(z+.5)*Math.log(t)-t+Math.log(x);}
    public static double logDensity(Вектор x, Вектор alpha) { if(x.size()!=alpha.size()||x.size()<2)throw new IllegalArgumentException();double sx=0,sa=0,s=0;for(int i=0;i<x.size();i++){double z=x.get(i),a=alpha.get(i);if(!(z>0&&z<1&&a>0&&Double.isFinite(a)))throw new IllegalArgumentException();sx+=z;sa+=a;s+=(a-1)*Math.log(z)-lg(a);}if(Math.abs(sx-1)>1e-12)throw new IllegalArgumentException();return s+lg(sa); }
    public static double логарифм_плотности(Вектор x, Вектор alpha) { return logDensity(x, alpha); }
}
