package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class МетодХаллея {
    private МетодХаллея() {}

    public static double root(DoubleUnaryOperator f, DoubleUnaryOperator d, DoubleUnaryOperator dd, double x, double tol, int limit) { if(!(tol>0&&Double.isFinite(tol))||limit<1)throw new IllegalArgumentException();for(int i=0;i<limit;i++){double a=f.applyAsDouble(x);if(Math.abs(a)<=tol&&Double.isFinite(x))return x;double b=d.applyAsDouble(x),q=dd.applyAsDouble(x),den=2*b*b-a*q;if(den==0||!Double.isFinite(den))throw new ArithmeticException();x-=2*a*b/den;if(!Double.isFinite(x))throw new ArithmeticException();}if(Math.abs(f.applyAsDouble(x))<=tol)return x;throw new ArithmeticException("Нет сходимости"); }
    public static double корень(DoubleUnaryOperator f, DoubleUnaryOperator d, DoubleUnaryOperator dd, double x, double tol, int limit) { return root(f, d, dd, x, tol, limit); }
}
