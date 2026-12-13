package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ИнтервальнаяАрифметика {
    private ИнтервальнаяАрифметика() {}

    private static void check(Вектор a){if(a.size()!=2||Double.isNaN(a.get(0))||Double.isNaN(a.get(1))||a.get(0)==Double.POSITIVE_INFINITY||a.get(1)==Double.NEGATIVE_INFINITY||a.get(0)>a.get(1))throw new IllegalArgumentException("Интервал");}
    private static Вектор out(double a,double b){return new Вектор(new double[]{Math.nextDown(a),Math.nextUp(b)});}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор сложить(Вектор a, Вектор b) { check(a);check(b);return out(a.get(0)+b.get(0),a.get(1)+b.get(1)); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор add(Вектор a, Вектор b) { return сложить(a, b); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор умножить(Вектор a, Вектор b) { check(a);check(b);double lo=Double.POSITIVE_INFINITY,hi=Double.NEGATIVE_INFINITY;for(double x:a.data())for(double y:b.data()){double z=x==0||y==0?0:x*y;lo=Math.min(lo,z);hi=Math.max(hi,z);}return out(lo,hi); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор mul(Вектор a, Вектор b) { return умножить(a, b); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор разделить(Вектор a, Вектор b) { check(a);check(b);if(b.get(0)<=0&&b.get(1)>=0)throw new ArithmeticException("Деление на интервал с нулём");double lo=Double.POSITIVE_INFINITY,hi=Double.NEGATIVE_INFINITY;for(double x:a.data())for(double y:b.data()){if(Double.isInfinite(x)&&Double.isInfinite(y))continue;double z=x/y;lo=Math.min(lo,z);hi=Math.max(hi,z);}if(Double.isInfinite(b.get(0))||Double.isInfinite(b.get(1))){lo=Math.min(lo,0);hi=Math.max(hi,0);}return out(lo,hi); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор div(Вектор a, Вектор b) { return разделить(a, b); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор вычесть(Вектор a,Вектор b){check(a);check(b);return out(a.get(0)-b.get(1),a.get(1)-b.get(0));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор sub(Вектор a,Вектор b){return вычесть(a,b);}

}
