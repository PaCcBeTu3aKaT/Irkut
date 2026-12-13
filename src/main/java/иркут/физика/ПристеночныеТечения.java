package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ПристеночныеТечения {
    private ПристеночныеТечения() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица блазиус(double etaMax, int steps) {
        finite(etaMax);require(etaMax>=5&&steps>=100&&etaMax/steps<=.1);double lo=0,hi=1,h=etaMax/steps;for(int k=0;k<45;k++){double mid=(lo+hi)/2;double[] q=trajectory(mid,h,steps,null);if(q[1]>1)hi=mid;else lo=mid;}double[] out=new double[Math.multiplyExact(Math.addExact(steps,1),4)];trajectory((lo+hi)/2,h,steps,out);return new Матрица(steps+1,4,out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица blasius(double etaMax, int steps) { return блазиус(etaMax, steps); }
    private static double[] trajectory(double z,double h,int n,double[] out){double f=0,u=0,v=z;for(int i=0;i<=n;i++){if(out!=null){out[4*i]=i*h;out[4*i+1]=f;out[4*i+2]=u;out[4*i+3]=v;}if(i==n)break;double a=-.5*f*v,b=-.5*(f+h*u/2)*(v+h*a/2),c=-.5*(f+h*(u+h*v/2)/2)*(v+h*b/2),d=-.5*(f+h*(u+h*(v+h*a/2)/2))*(v+h*c);f=result(f+h*(u+2*(u+h*v/2)+2*(u+h*(v+h*a/2)/2)+(u+h*(v+h*b/2)))/6);u=result(u+h*(v+2*(v+h*a/2)+2*(v+h*b/2)+(v+h*c))/6);v=result(v+h*(a+2*b+2*c+d)/6);}return new double[]{f,u,v};}
}
