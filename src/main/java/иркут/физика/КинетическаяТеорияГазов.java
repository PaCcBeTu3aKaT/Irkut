package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class КинетическаяТеорияГазов {
    private КинетическаяТеорияГазов() {}

    public static double максвелл(double velocity, double temperature, double mass) { double a=Физика.положительное(mass)/(Физика.kB*Физика.положительное(temperature));return Math.sqrt(a/(2*Math.PI))*Math.exp(-.5*a*velocity*velocity); }
    public static double maxwell1D(double velocity, double temperature, double mass) { return максвелл(velocity, temperature, mass); }
    public static double средняя_длина_пробега(double density, double diameter) { return 1/(Math.sqrt(2)*Math.PI*Физика.положительное(density)*Физика.положительное(diameter)*diameter); }
    public static double meanFreePath(double density, double diameter) { return средняя_длина_пробега(density, diameter); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица перенос(Матрица distribution, Вектор velocities, double dx, double dt, int steps) { int n=distribution.rows(),m=distribution.cols();if(velocities.size()!=m||!(dx>0&&Double.isFinite(dx)&&dt>=0&&Double.isFinite(dt))||steps<0)throw new IllegalArgumentException("Кинетика");double[] u=new double[n*m];for(int j=0;j<m;j++)if(!(Math.abs(velocities.get(j))*dt/dx<=1))throw new IllegalArgumentException("CFL");for(int i=0;i<n;i++)for(int j=0;j<m;j++){double x=distribution.get(i,j);if(!(x>=0&&Double.isFinite(x)))throw new IllegalArgumentException("Распределение");u[i*m+j]=x;}if(steps>0){double[] v=new double[n*m];for(int k=0;k<steps;k++){for(int j=0;j<m;j++){double c=velocities.get(j)*dt/dx,ac=Math.abs(c),om=1-ac;int off=c>=0?n-1:1;for(int i=0;i<n;i++)v[i*m+j]=om*u[i*m+j]+ac*u[((i+off)%n)*m+j];}double[] sw=u;u=v;v=sw;}}return new Матрица(n,m,u); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица transport(Матрица distribution, Вектор velocities, double dx, double dt, int steps) { return перенос(distribution, velocities, dx, dt, steps); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор релаксация(Вектор distribution, Вектор equilibrium, double dt, double tau) { if(distribution.size()!=equilibrium.size()||!(dt>=0&&Double.isFinite(dt)))throw new IllegalArgumentException("BGK");double a=Math.exp(-dt/Физика.положительное(tau));double[] out=new double[distribution.size()];for(int i=0;i<out.length;i++){double f=distribution.get(i),g=equilibrium.get(i);if(!(f>=0&&g>=0&&Double.isFinite(f)&&Double.isFinite(g)))throw new IllegalArgumentException("Распределение");out[i]=a*f+(1-a)*g;}return new Вектор(out); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор bgkRelax(Вектор distribution, Вектор equilibrium, double dt, double tau) { return релаксация(distribution, equilibrium, dt, tau); }

    private static double[] probability(double[] x,double b,double c){double max=Double.NEGATIVE_INFINITY;double[] p=new double[x.length];for(int j=0;j<x.length;j++){p[j]=b*x[j]+c*x[j]*x[j];max=Math.max(max,p[j]);}double s=0;for(int j=0;j<x.length;j++){p[j]=Math.exp(p[j]-max);s+=p[j];}for(int j=0;j<x.length;j++)p[j]/=s;return p;}
    private static double[] moments(double[] x,double[] p){double[] m=new double[4];for(int i=0;i<x.length;i++){double v=x[i];for(int j=0;j<4;j++){m[j]+=p[i]*v;v*=x[i];}}return m;}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор равновесие(Вектор distribution, Вектор velocities, double tol, int maxIterations) { int n=distribution.size();if(n!=velocities.size()||n<3||!(tol>0&&tol<1)||maxIterations<1)throw new IllegalArgumentException("BGK");double[] f=distribution.data(),v=velocities.data();double scale=0,mass=0;for(int i=0;i<n;i++){if(!(f[i]>=0&&Double.isFinite(f[i])&&Double.isFinite(v[i])))throw new IllegalArgumentException("BGK");mass+=f[i];scale=Math.max(scale,Math.abs(v[i]));}if(mass==0)return distribution;if(!(Double.isFinite(mass)&&scale>0))throw new IllegalArgumentException("BGK");for(int i=0;i<n;i++){v[i]/=scale;f[i]/=mass;}double[] target=moments(v,f);double b=0,c=0;for(int k=0;k<maxIterations;k++){double[] p=probability(v,b,c),m=moments(v,p);double r=target[0]-m[0],s=target[1]-m[1],err=Math.hypot(r,s);if(err<=tol){for(int i=0;i<n;i++)p[i]*=mass;return new Вектор(p);}double a=m[1]-m[0]*m[0],d=m[3]-m[1]*m[1],z=m[2]-m[0]*m[1],det=a*d-z*z;if(!(det>0))throw new ArithmeticException("BGK: вырожденная дискретная мера");double db=(d*r-z*s)/det,dc=(a*s-z*r)/det;boolean ok=false;for(double l=1;l>=1.0/65536;l*=.5){double[] q=moments(v,probability(v,b+l*db,c+l*dc));if(Math.hypot(target[0]-q[0],target[1]-q[1])<err){b+=l*db;c+=l*dc;ok=true;break;}}if(!ok)throw new ArithmeticException("BGK: нет сходимости");}throw new ArithmeticException("BGK: лимит"); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор equilibrium(Вектор distribution, Вектор velocities, double tol, int maxIterations) { return равновесие(distribution, velocities, tol, maxIterations); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица болцман_BGK(Матрица initial, Вектор velocities, double dx, double dt, double tau, int steps, double tol, int maxIterations) { Физика.положительное(tau);if(steps<0||!(dt>=0&&Double.isFinite(dt)))throw new IllegalArgumentException("BGK");Матрица u=перенос(initial,velocities,dx,dt,0);for(int k=0;k<steps;k++){u=перенос(u,velocities,dx,dt,1);int r=u.rows(),c=u.cols();double[] out=new double[r*c];double[] row=new double[c];for(int i=0;i<r;i++){for(int j=0;j<c;j++)row[j]=u.get(i,j);Вектор f=new Вектор(row);Вектор rel=релаксация(f,равновесие(f,velocities,tol,maxIterations),dt,tau);for(int j=0;j<c;j++)out[i*c+j]=rel.get(j);}u=new Матрица(r,c,out);}return u; }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица boltzmannBGK(Матрица initial, Вектор velocities, double dx, double dt, double tau, int steps, double tol, int maxIterations) { return болцман_BGK(initial, velocities, dx, dt, tau, steps, tol, maxIterations); }
}
