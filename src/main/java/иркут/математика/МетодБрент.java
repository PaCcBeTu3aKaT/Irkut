package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class МетодБрент {
    private МетодБрент() {}
    private static void require(boolean ok){иркут.наука.внутреннее.Ядро.require(ok);}
    private static void finite(double... a){иркут.наука.внутреннее.Ядро.finite(a);}

    public static double корень(DoubleUnaryOperator f, double a, double b, double tol, int max) { finite(a,b,tol);require(a<b&&tol>0&&max>0);double fa=f.applyAsDouble(a),fb=f.applyAsDouble(b);finite(fa,fb);if(fa==0)return a;if(fb==0)return b;require(Math.copySign(1,fa)!=Math.copySign(1,fb));double c=a,fc=fa,d=c;boolean bisected=true;for(int k=0;k<max;k++){if(Math.abs(fa)<Math.abs(fb)){double t=a;a=b;b=t;t=fa;fa=fb;fb=t;}if(fb==0||Math.abs(b-a)<=tol||Math.nextUp(Math.min(a,b))>=Math.max(a,b))return b;double s;if(fa!=fc&&fb!=fc)s=a*fb*fc/((fa-fb)*(fa-fc))+b*fa*fc/((fb-fa)*(fb-fc))+c*fa*fb/((fc-fa)*(fc-fb));else s=b-fb*((b-a)/(fb-fa));double bound=.75*a+.25*b;boolean reject=!Double.isFinite(s)||s<=Math.min(bound,b)||s>=Math.max(bound,b)||(bisected&&Math.abs(s-b)>=Math.abs(b-c)/2)||(!bisected&&Math.abs(s-b)>=Math.abs(c-d)/2)||(bisected&&Math.abs(b-c)<tol)||(!bisected&&Math.abs(c-d)<tol);if(reject){s=a*.5+b*.5;bisected=true;}else bisected=false;double fs=f.applyAsDouble(s);finite(fs);if(fs==0)return s;d=c;c=b;fc=fb;if(Math.copySign(1,fa)!=Math.copySign(1,fs)){b=s;fb=fs;}else{a=s;fa=fs;}}throw new ArithmeticException("Лимит Брента"); }
    public static double root(DoubleUnaryOperator f, double a, double b, double tol, int max) { return корень(f, a, b, tol, max); }
}
