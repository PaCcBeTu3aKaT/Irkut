package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class МетодМинимумаБрента {
    private МетодМинимумаБрента() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double минимизировать(DoubleUnaryOperator f, double a, double b, double tol, int limit) {
        finite(a,b,tol);require(f!=null&&a<b&&Double.isFinite(b-a)&&tol>0&&limit>0);double g=.3819660112501051,x=a+g*(b-a),w=x,v=x,fx=result(f.applyAsDouble(x)),fw=fx,fv=fx,d=0,e=0;for(int it=0;it<limit;it++){double mid=a+(b-a)*.5,t=Math.max(tol,Math.ulp(x)*4);if(Math.abs(x-mid)<=2*t-(b-a)*.5)return x;double p=0,q=0,r=0;if(Math.abs(e)>t){r=(x-w)*(fx-fv);q=(x-v)*(fx-fw);p=(x-v)*q-(x-w)*r;q=2*(q-r);if(q>0)p=-p;q=Math.abs(q);r=e;e=d;if(q>0&&Math.abs(p)<Math.abs(.5*q*r)&&p>q*(a-x)&&p<q*(b-x)){d=p/q;double u=x+d;if(u-a<2*t||b-u<2*t)d=Math.copySign(t,mid-x);}else{e=x<mid?b-x:a-x;d=g*e;}}else{e=x<mid?b-x:a-x;d=g*e;}double u=x+(Math.abs(d)>=t?d:Math.copySign(t,d)),fu=result(f.applyAsDouble(u));if(fu<=fx){if(u<x)b=x;else a=x;v=w;fv=fw;w=x;fw=fx;x=u;fx=fu;}else{if(u<x)a=u;else b=u;if(fu<=fw||w==x){v=w;fv=fw;w=u;fw=fu;}else if(fu<=fv||v==x||v==w){v=u;fv=fu;}}}throw new ArithmeticException("Брент не сошёлся");
    }
    public static double minimize(DoubleUnaryOperator f, double a, double b, double tol, int limit) { return минимизировать(f, a, b, tol, limit); }

}
