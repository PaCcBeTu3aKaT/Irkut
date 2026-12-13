package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class МетодСекущих {
    private МетодСекущих() {}

    public static double root(DoubleUnaryOperator f, double a, double b, double tol, int limit) { if(!(tol>0&&Double.isFinite(tol))||limit<1)throw new IllegalArgumentException();double fa=f.applyAsDouble(a),fb=f.applyAsDouble(b);for(int i=0;i<limit;i++){if(!Double.isFinite(fa)||!Double.isFinite(fb)||!Double.isFinite(b))throw new ArithmeticException();if(Math.abs(fb)<=tol)return b;if(fa==fb)throw new ArithmeticException();double c=b-fb*((b-a)/(fb-fa));a=b;fa=fb;b=c;fb=f.applyAsDouble(b);}if(Double.isFinite(fb)&&Math.abs(fb)<=tol)return b;throw new ArithmeticException("Нет сходимости"); }
    public static double корень(DoubleUnaryOperator f, double a, double b, double tol, int limit) { return root(f, a, b, tol, limit); }
}
