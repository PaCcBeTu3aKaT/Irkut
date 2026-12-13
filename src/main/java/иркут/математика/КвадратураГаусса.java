package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class КвадратураГаусса {
    private КвадратураГаусса() {}

    public static double лежандр(DoubleUnaryOperator f, double a, double b, int order) { if(order<1||!Double.isFinite(a)||!Double.isFinite(b)||!Double.isFinite(b-a))throw new IllegalArgumentException("Квадратура");double mid=a+(b-a)*.5,half=(b-a)*.5,sum=0,comp=0;for(int i=0;i<(order+1L)/2;i++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();double x=Math.cos(Math.PI*(i+.75)/(order+.5)),dp=0;boolean ok=false;for(int it=0;it<100;it++){double p=1,q=0;for(int j=1;j<=order;j++){double z=((2.0*j-1)*x*p-(j-1.0)*q)/j;q=p;p=z;if(j==order)break;}dp=order*(q-x*p)/(1-x*x);double d=p/dp;x-=d;if(Math.abs(d)<=4*Math.ulp(1.0)){ok=true;break;}}if(!ok)throw new ArithmeticException("Узел Гаусса");double p=1,q=0;for(int j=1;j<=order;j++){double z=((2.0*j-1)*x*p-(j-1.0)*q)/j;q=p;p=z;if(j==order)break;}dp=order*(q-x*p)/(1-x*x);double w=2/((1-x*x)*dp*dp);double v=w*f.applyAsDouble(mid+half*x);if(i!=order-1-i)v+=w*f.applyAsDouble(mid-half*x);if(!Double.isFinite(v))throw new ArithmeticException("Неконечный интеграл");double y=v-comp,t=sum+y;comp=(t-sum)-y;sum=t;}double result=half*sum;if(!Double.isFinite(result))throw new ArithmeticException("Неконечный интеграл");return result; }
    public static double legendre(DoubleUnaryOperator f, double a, double b, int order) { return лежандр(f, a, b, order); }
}
