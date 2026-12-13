package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class МетодРиддерса {
    private МетодРиддерса() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    public static double корень(DoubleUnaryOperator f, double a, double b, double tol, int max) {
        finite(a,b,tol);require(a<b&&tol>0&&max>0);double fa=f.applyAsDouble(a),fb=f.applyAsDouble(b);finite(fa,fb);if(fa==0)return a;if(fb==0)return b;require(Math.copySign(1,fa)!=Math.copySign(1,fb));for(int i=0;i<max;i++){double m=a/2+b/2,fm=f.applyAsDouble(m);finite(fm);if(fm==0||b-a<=tol||m==a||m==b)return m;double scale=Math.max(Math.abs(fm),Math.max(Math.abs(fa),Math.abs(fb))),u=fa/scale,v=fb/scale,w=fm/scale;double s=Math.sqrt(w*w-u*v),x=s>0?m+(m-a)*Math.copySign(1,fa)*w/s:m;if(!(x>a&&x<b))x=m;double fx=f.applyAsDouble(x);finite(fx);if(fx==0)return x;if(Math.copySign(1,fm)!=Math.copySign(1,fx)){a=Math.min(m,x);b=Math.max(m,x);fa=m<x?fm:fx;fb=m<x?fx:fm;}else if(Math.copySign(1,fa)!=Math.copySign(1,fx)){b=x;fb=fx;}else{a=x;fa=fx;}if(b-a<=tol)return a/2+b/2;}throw new ArithmeticException("Риддерс не сошёлся");
    }
    public static double root(DoubleUnaryOperator f, double a, double b, double tol, int max) { return корень(f, a, b, tol, max); }

}
