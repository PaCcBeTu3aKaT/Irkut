package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class УравнениеБрюсселятор {
    private УравнениеБрюсселятор() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(double x, double y, double a, double b, double step, int steps) {
        finite(x,y,a,b,step);require(x>=0&&y>=0&&a>0&&b>=0&&step>0&&steps>=0);double[] s={x,y};for(int i=0;i<steps;i++){иркут.наука.внутреннее.Ядро.cancel();double[] k=rhs(s[0],s[1],a,b),l=rhs(s[0]+step*k[0]/2,s[1]+step*k[1]/2,a,b),m=rhs(s[0]+step*l[0]/2,s[1]+step*l[1]/2,a,b),n=rhs(s[0]+step*m[0],s[1]+step*m[1],a,b);for(int j=0;j<2;j++){s[j]=result(s[j]+step/6*(k[j]+2*l[j]+2*m[j]+n[j]));if(s[j]<0)throw new ArithmeticException("Уменьшите шаг");}}return new Вектор(s);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(double x, double y, double a, double b, double step, int steps) { return эволюция(x, y, a, b, step, steps); }
    public static double критическое_b(double a) {
        finite(a);require(a>0);return result(1+a*a);
    }
    public static double criticalB(double a) { return критическое_b(a); }
    private static double[] rhs(double x,double y,double a,double b){double q=x*x*y;return new double[]{a-(b+1)*x+q,b*x-q};}
}
