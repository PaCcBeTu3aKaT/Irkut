package иркут.физика;

import иркут.математика.Матрица;
import иркут.рантайм.IrkutMetadata;

public final class МолекулярнаяДинамика {
    private МолекулярнаяДинамика(){}
    private static double finite(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечное состояние частиц");return x;}
    private static void params(double mass,double eps,double sigma,double box){if(!(mass>0&&eps>=0&&sigma>0&&box>0&&Double.isFinite(mass)&&Double.isFinite(eps)&&Double.isFinite(sigma)&&Double.isFinite(box)))throw new IllegalArgumentException("Параметры частиц");}
    private static double wrap(double x,double box){double r=x%box;return r<0?r+box:r;}
    private static double[] stateFlat(Матрица initial,double box){if(initial.cols()!=6)throw new IllegalArgumentException("Нужны строки x,y,z,vx,vy,vz");double[] a=initial.data();int n=initial.rows();for(int i=0;i<n;i++){int o=i*6;for(int j=0;j<6;j++)finite(a[o+j]);for(int j=0;j<3;j++)a[o+j]=wrap(a[o+j],box);}return a;}
    private static double forcesFlat(double[] a,double[] f,int n,double eps,double sigma,double box){double potential=0;java.util.Arrays.fill(f,0);double dx,dy,dz;for(int i=0;i<n;i++)for(int j=i+1;j<n;j++){int oi=i*6,oj=j*6,fi=i*3,fj=j*3;double x=a[oi]-a[oj];dx=x-box*Math.rint(x/box);x=a[oi+1]-a[oj+1];dy=x-box*Math.rint(x/box);x=a[oi+2]-a[oj+2];dz=x-box*Math.rint(x/box);double r2=dx*dx+dy*dy+dz*dz;if(!(r2>0&&Double.isFinite(r2)))throw new ArithmeticException("Совпадение частиц или неконечное расстояние");double s2=sigma/Math.sqrt(r2);s2*=s2;double s6=s2*s2*s2;double v=finite(4*eps*s6*(s6-1));potential=finite(potential+v);double factor=finite(24*eps*s6*(2*s6-1)/r2);double fx=finite(factor*dx),fy=finite(factor*dy),fz=finite(factor*dz);f[fi]=finite(f[fi]+fx);f[fj]=finite(f[fj]-fx);f[fi+1]=finite(f[fi+1]+fy);f[fj+1]=finite(f[fj+1]-fy);f[fi+2]=finite(f[fi+2]+fz);f[fj+2]=finite(f[fj+2]-fz);}return potential;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Матрица верле(Матрица initial,double mass,double eps,double sigma,double box,double dt,int steps){params(mass,eps,sigma,box);if(!(dt>0&&Double.isFinite(dt))||steps<0)throw new IllegalArgumentException("Шаг или число шагов");int n=initial.rows();double[] a=stateFlat(initial,box),f=new double[n*3];forcesFlat(a,f,n,eps,sigma,box);for(int s=0;s<steps;s++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();for(int i=0;i<n;i++){int o=i*6,fo=i*3;for(int k=0;k<3;k++){a[o+k+3]=finite(a[o+k+3]+.5*dt*(f[fo+k]/mass));a[o+k]=wrap(finite(a[o+k]+dt*a[o+k+3]),box);}}forcesFlat(a,f,n,eps,sigma,box);for(int i=0;i<n;i++){int o=i*6,fo=i*3;for(int k=0;k<3;k++)a[o+k+3]=finite(a[o+k+3]+.5*dt*(f[fo+k]/mass));}}return new Матрица(n,6,a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Матрица verlet(Матрица initial,double mass,double eps,double sigma,double box,double dt,int steps){return верле(initial,mass,eps,sigma,box,dt,steps);}
    public static double энергия(Матрица initial,double mass,double eps,double sigma,double box){params(mass,eps,sigma,box);int n=initial.rows();double[] a=stateFlat(initial,box);double e=forcesFlat(a,new double[n*3],n,eps,sigma,box);for(int i=0;i<n;i++){int o=i*6;for(int k=3;k<6;k++)e=finite(e+.5*mass*a[o+k]*a[o+k]);}return e;}
    public static double energy(Матрица initial,double mass,double eps,double sigma,double box){return энергия(initial,mass,eps,sigma,box);}
}
