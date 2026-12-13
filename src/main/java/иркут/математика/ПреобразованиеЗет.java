package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class ПреобразованиеЗет {
    private ПреобразованиеЗет() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evaluate(Вектор x, double re, double im) { double scale=Math.max(Math.abs(re),Math.abs(im));if(!(scale>0&&Double.isFinite(scale)))throw new IllegalArgumentException();double a=re/scale,b=im/scale,d=a*a+b*b,qr=a/d/scale,qi=-b/d/scale,u=0,v=0;for(int j=x.size()-1;j>=0;j--){double t=u*qr-v*qi+x.get(j);v=u*qi+v*qr;u=t;}if(!Double.isFinite(u)||!Double.isFinite(v))throw new ArithmeticException();return new Вектор(new double[]{u,v}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор вычислить(Вектор x, double re, double im) { return evaluate(x, re, im); }
}
