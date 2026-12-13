package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class МетодРомберга {
    private МетодРомберга() {}

    public static double integrate(DoubleUnaryOperator f, double a, double b, int levels) { if(levels<1||levels>24||!Double.isFinite(a)||!Double.isFinite(b))throw new IllegalArgumentException();double[] t=new double[levels];t[0]=(b-a)*(f.applyAsDouble(a)+f.applyAsDouble(b))/2;for(int k=1;k<levels;k++){int n=1<<k;double h=(b-a)/n,s=0;for(int i=1;i<n;i+=2)s+=f.applyAsDouble(a+i*h);double old=t[0];t[0]=old/2+h*s;double q=4;for(int j=1;j<=k;j++){double p=t[j];t[j]=t[j-1]+(t[j-1]-old)/(q-1);old=p;q*=4;}}if(!Double.isFinite(t[levels-1]))throw new ArithmeticException();return t[levels-1]; }
    public static double интегрировать(DoubleUnaryOperator f, double a, double b, int levels) { return integrate(f, a, b, levels); }
}
