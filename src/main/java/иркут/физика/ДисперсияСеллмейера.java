package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ДисперсияСеллмейера {
    private ДисперсияСеллмейера() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double показатель(double wavelength, Вектор b, Вектор c) {
        return values(wavelength,b,c)[0];
    }
    public static double index(double wavelength, Вектор b, Вектор c) { return показатель(wavelength, b, c); }
    public static double групповой_показатель(double wavelength, Вектор b, Вектор c) {
        return values(wavelength,b,c)[1];
    }
    public static double groupIndex(double wavelength, Вектор b, Вектор c) { return групповой_показатель(wavelength, b, c); }
    private static double[] values(double w,Вектор b,Вектор c){finite(w);require(w>0&&b.size()==c.size());double w2=result(w*w),s=1,d=0;require(w2>0);for(int i=0;i<b.size();i++){double a=b.get(i),z=c.get(i),q=w2-z;finite(a,z);require(q!=0);s+=a*w2/q;d+=a*w2/q*(z/q);}require(Double.isFinite(s)&&s>0);double n=Math.sqrt(s);return new double[]{n,result(n+d/n)};}
}
