package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class КвадратураКронрода {

    private КвадратураКронрода() {}
    private static final double[] X={.9914553711208126,.9491079123427585,.8648644233597691,.7415311855993945,.5860872354676911,.4058451513773972,.2077849550078985,0};
    private static final double[] K={.02293532201052922,.06309209262997855,.1047900103222502,.1406532597155259,.1690047266392679,.1903505780647854,.2044329400752989,.2094821410847278};
    private static final double[] G={.1294849661688697,.2797053914892766,.3818300505051189,.4179591836734694};
    private static double[] panel(DoubleUnaryOperator f,double a,double b){double h=(b-a)/2,m=.5*a+.5*b;double center=f.applyAsDouble(m),k=center*K[7],g=center*G[3];for(int i=0;i<7;i++){double v=f.applyAsDouble(m-h*X[i])+f.applyAsDouble(m+h*X[i]);k+=K[i]*v;if(i%2==1)g+=G[i/2]*v;}k*=h;g*=h;if(!Double.isFinite(k)||!Double.isFinite(g))throw new ArithmeticException("Неконечный интеграл");return new double[]{a,b,k,Math.abs(k-g)};}

    public static double интеграл(DoubleUnaryOperator f, double a, double b, double atol, double rtol, int maxIntervals) {
        if(!Double.isFinite(b-a)||!(atol>0&&Double.isFinite(atol)&&rtol>=0&&Double.isFinite(rtol))||maxIntervals<1)throw new IllegalArgumentException("Квадратура");if(a==b)return 0;double sign=a<b?1:-1;double lo=Math.min(a,b),hi=Math.max(a,b);var queue=new PriorityQueue<double[]>((x,y)->Double.compare(y[3],x[3]));double[] q=panel(f,lo,hi);queue.add(q);double sum=q[2],err=q[3];while(err>Math.max(atol,rtol*Math.abs(sum))){if(queue.size()>=maxIntervals)throw new ArithmeticException("Лимит квадратуры");if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();q=queue.remove();double mid=.5*q[0]+.5*q[1];if(mid==q[0]||mid==q[1])throw new ArithmeticException("Шаг квадратуры");var l=panel(f,q[0],mid);var r=panel(f,mid,q[1]);sum+=l[2]+r[2]-q[2];err=Math.max(0,err+l[3]+r[3]-q[3]);if(!Double.isFinite(sum)||!Double.isFinite(err))throw new ArithmeticException("Переполнение");queue.add(l);queue.add(r);}return sign*sum;
    }
    public static double integrate(DoubleUnaryOperator f, double a, double b, double atol, double rtol, int maxIntervals) { return интеграл(f, a, b, atol, rtol, maxIntervals); }
}
