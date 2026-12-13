package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class ПреобразованиеЛапласа {
    private ПреобразованиеЛапласа() {}


    public static double конечное(DoubleUnaryOperator f, double s, double end, int panels) {
        if(!Double.isFinite(s)||!(end>0&&Double.isFinite(end))||panels<2||panels%2!=0)throw new IllegalArgumentException();double h=end/panels,sum=0,cor=0;for(int i=0;i<=panels;i++){double t=i*h,v=f.applyAsDouble(t)*Math.exp(-s*t)*(i==0||i==panels?1:i%2==0?2:4);if(!Double.isFinite(v))throw new ArithmeticException();double q=v-cor,z=sum+q;cor=(z-sum)-q;sum=z;}return sum*h/3;
    }
    public static double finiteTransform(DoubleUnaryOperator f, double s, double end, int panels) { return конечное(f, s, end, panels); }

    public static double свёртка(DoubleUnaryOperator f, DoubleUnaryOperator g, double t, int panels) {
        if(!(t>=0&&Double.isFinite(t))||panels<2||panels%2!=0)throw new IllegalArgumentException();if(t==0)return 0;return конечное(x->f.applyAsDouble(x)*g.applyAsDouble(t-x),0,t,panels);
    }
    public static double convolution(DoubleUnaryOperator f, DoubleUnaryOperator g, double t, int panels) { return свёртка(f, g, t, panels); }
}
