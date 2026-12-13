package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ПроекцияНаШар {
    private ПроекцияНаШар() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор проекция(Вектор x, double radius) {
        finite(radius);require(radius>=0);double[] a=x.data();finite(a);double scale=0;for(double v:a)scale=Math.max(scale,Math.abs(v));if(scale==0)return new Вектор(a);double s=0;for(double v:a){double q=v/scale;s+=q*q;}double norm=Math.sqrt(s),factor=(radius/scale)/norm;if(factor<1)for(int i=0;i<a.length;i++)a[i]=(a[i]/scale)*(radius/norm);return new Вектор(a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор project(Вектор x, double radius) { return проекция(x, radius); }

}
