package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class УравнениеДюффинга {
    private УравнениеДюффинга() {}
private static double f(double x,double v,double t,double d,double a,double b,double force,double w){return force*Math.cos(w*t)-d*v-a*x-b*x*x*x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(double x, double v, double damping, double alpha, double beta, double force, double omega, double dt, int steps) { if(!(dt>=0&&Double.isFinite(dt))||steps<0)throw new IllegalArgumentException();for(double q:new double[]{x,v,damping,alpha,beta,force,omega})Физика.конечное(q);for(int i=0;i<steps;i++){double t=i*dt,a=f(x,v,t,damping,alpha,beta,force,omega),b=f(x+dt*v/2,v+dt*a/2,t+dt/2,damping,alpha,beta,force,omega),c=f(x+dt*(v+dt*a/2)/2,v+dt*b/2,t+dt/2,damping,alpha,beta,force,omega),d=f(x+dt*(v+dt*b/2),v+dt*c,t+dt,damping,alpha,beta,force,omega);x+=dt*(6*v+dt*(a+b+c))/6;v+=dt*(a+2*b+2*c+d)/6;Физика.конечное(x);Физика.конечное(v);}return new Вектор(new double[]{x,v}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(double x, double v, double damping, double alpha, double beta, double force, double omega, double dt, int steps) { return evolve(x, v, damping, alpha, beta, force, omega, dt, steps); }
}
