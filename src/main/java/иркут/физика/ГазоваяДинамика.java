package иркут.физика;

import иркут.математика.Матрица;
import иркут.рантайм.IrkutMetadata;

public final class ГазоваяДинамика {
    private ГазоваяДинамика(){}
    private static double finite(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечное состояние газа");return x;}
    private static double positive(double x){if(!(x>0&&Double.isFinite(x)))throw new ArithmeticException("Неположительная плотность или давление");return x;}
    private static double pressure(double[] u,int off,double gamma){return positive((gamma-1)*(u[off+2]-.5*u[off+1]*(u[off+1]/positive(u[off]))));}
    private static double speed(double[] u,int off,double gamma){return finite(Math.abs(u[off+1]/u[off])+Math.sqrt(gamma*pressure(u,off,gamma)/u[off]));}
    private static void fluxInto(double[] u,int off,double gamma,double[] out){double v=u[off+1]/u[off],p=pressure(u,off,gamma);out[0]=u[off+1];out[1]=finite(u[off+1]*v+p);out[2]=finite((u[off+2]+p)*v);}
    private static void rusanovInto(double[] u,int lOff,int rOff,double gamma,double[] fl,double[] fr,double[] f,int fOff){double a=Math.max(speed(u,lOff,gamma),speed(u,rOff,gamma));fluxInto(u,lOff,gamma,fl);fluxInto(u,rOff,gamma,fr);for(int i=0;i<3;i++)f[fOff+i]=finite(.5*fl[i]+.5*fr[i]-.5*a*(u[rOff+i]-u[lOff+i]));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Матрица эйлер1D(Матрица initial,double dx,double duration,double gamma,double cfl,boolean periodic,int maxSteps){
        if(initial.cols()!=3||initial.rows()<2||!(dx>0&&duration>=0&&gamma>1&&cfl>0&&cfl<=.5&&Double.isFinite(dx)&&Double.isFinite(duration)&&Double.isFinite(gamma))||maxSteps<1)throw new IllegalArgumentException("Параметры газовой динамики");
        int n=initial.rows();double[] u=initial.data(),f=new double[(n+1)*3],fl=new double[3],fr=new double[3];for(int i=0;i<n;i++){int o=i*3;double rho=positive(u[o]),v=finite(u[o+1]),p=positive(u[o+2]);u[o]=rho;u[o+1]=finite(rho*v);u[o+2]=finite(p/(gamma-1)+.5*rho*v*v);pressure(u,o,gamma);}
        double t=0;int step=0;while(t<duration){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();if(step++>=maxSteps)throw new ArithmeticException("Исчерпан лимит шагов");double a=0;for(int i=0;i<n;i++)a=Math.max(a,speed(u,i*3,gamma));double dt=Math.min(duration-t,cfl*dx/a);if(!(dt>0&&t+dt>t))throw new ArithmeticException("Шаг ниже точности");for(int i=1;i<n;i++)rusanovInto(u,(i-1)*3,i*3,gamma,fl,fr,f,i*3);rusanovInto(u,periodic?(n-1)*3:0,0,gamma,fl,fr,f,0);if(periodic)System.arraycopy(f,0,f,n*3,3);else rusanovInto(u,(n-1)*3,(n-1)*3,gamma,fl,fr,f,n*3);double ratio=dt/dx;for(int i=0;i<n;i++){int o=i*3,no=o+3;for(int k=0;k<3;k++)u[o+k]=finite(u[o+k]-ratio*(f[no+k]-f[o+k]));pressure(u,o,gamma);}t=dt==duration-t?duration:t+dt;}
        for(int i=0;i<n;i++){int o=i*3;double p=pressure(u,o,gamma);u[o+1]/=u[o];u[o+2]=p;}return new Матрица(n,3,u);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Матрица euler1D(Матрица initial,double dx,double duration,double gamma,double cfl,boolean periodic,int maxSteps){return эйлер1D(initial,dx,duration,gamma,cfl,periodic,maxSteps);}
}
