package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class УравнениеВанДерПоля {
    private УравнениеВанДерПоля() {}
private static double f(double x,double v,double m){return m*(1-x*x)*v-x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(double x, double v, double mu, double dt, int steps) { Физика.конечное(x);Физика.конечное(v);Физика.неотрицательное(mu);Физика.неотрицательное(dt);if(steps<0)throw new IllegalArgumentException();for(int i=0;i<steps;i++){double a=f(x,v,mu),b=f(x+dt*v/2,v+dt*a/2,mu),c=f(x+dt*(v+dt*a/2)/2,v+dt*b/2,mu),d=f(x+dt*(v+dt*b/2),v+dt*c,mu);x+=dt*(6*v+dt*(a+b+c))/6;v+=dt*(a+2*b+2*c+d)/6;Физика.конечное(x);Физика.конечное(v);}return new Вектор(new double[]{x,v}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(double x, double v, double mu, double dt, int steps) { return evolve(x, v, mu, dt, steps); }
}
