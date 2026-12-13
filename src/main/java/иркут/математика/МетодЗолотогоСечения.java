package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class МетодЗолотогоСечения {
    private МетодЗолотогоСечения() {}

    public static double минимум(DoubleUnaryOperator f, double a, double b, double tol, int max) { Ядро.finite(a,b,tol);Ядро.require(a<b&&Double.isFinite(b-a)&&tol>0&&max>0);double r=(Math.sqrt(5)-1)/2,c=b-r*(b-a),d=a+r*(b-a),fc=f.applyAsDouble(c),fd=f.applyAsDouble(d);Ядро.finite(fc,fd);for(int i=0;i<max;i++){Ядро.cancel();if(b-a<=tol||Math.nextUp(a)>=b)return a+(b-a)/2;if(fc<=fd){b=d;d=c;fd=fc;c=b-r*(b-a);fc=f.applyAsDouble(c);Ядро.finite(fc);}else{a=c;c=d;fc=fd;d=a+r*(b-a);fd=f.applyAsDouble(d);Ядро.finite(fd);}}throw new ArithmeticException("Лимит золотого сечения"); }
    public static double minimize(DoubleUnaryOperator f, double a, double b, double tol, int max) { return минимум(f, a, b, tol, max); }
}
