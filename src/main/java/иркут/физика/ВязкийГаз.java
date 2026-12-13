package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;

public final class ВязкийГаз {
    private ВязкийГаз() {}
    private static double pressure(double[] u,int off,double gamma){return Физика.положительное((gamma-1)*(u[off+2]-.5*u[off+1]*(u[off+1]/Физика.положительное(u[off]))));}
    private static double speed(double[] u,int off,double g){return Физика.конечное(Math.abs(u[off+1]/u[off])+Math.sqrt(g*pressure(u,off,g)/u[off]));}
    private static void fluxInto(double[] u,int off,double g,double[] out){double v=u[off+1]/u[off],p=pressure(u,off,g);out[0]=u[off+1];out[1]=u[off+1]*v+p;out[2]=(u[off+2]+p)*v;}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица навье_стокс1D(Матрица initial, double dx, double duration, double gamma, double gasConstant, double viscosity, double conductivity, double cfl, int maxSteps) {
        if(initial.cols()!=3||initial.rows()<2||!(gamma>1&&Double.isFinite(gamma)&&duration>=0&&Double.isFinite(duration)&&viscosity>=0&&Double.isFinite(viscosity)&&conductivity>=0&&Double.isFinite(conductivity)&&cfl>0&&cfl<=.4)||maxSteps<1)throw new IllegalArgumentException("Параметры газа");Физика.положительное(dx);Физика.положительное(gasConstant);double cv=gasConstant/(gamma-1);int n=initial.rows();double[] u=initial.data(),f=new double[n*3],fl=new double[3],fr=new double[3];for(int i=0;i<n;i++){int o=i*3;double rho=Физика.положительное(u[o]),v=Физика.конечное(u[o+1]),p=Физика.положительное(u[o+2]);u[o]=rho;u[o+1]=Физика.конечное(rho*v);u[o+2]=Физика.конечное(p/(gamma-1)+.5*rho*v*v);pressure(u,o,gamma);}double t=0;int step=0;while(t<duration){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();if(step++>=maxSteps)throw new ArithmeticException("Лимит шагов");double a=0,d=0;for(int i=0;i<n;i++){int o=i*3;a=Math.max(a,speed(u,o,gamma));d=Math.max(d,Math.max(4*viscosity/3,conductivity/cv)/u[o]);}double dt=Math.min(duration-t,cfl/(a/dx+2*d/dx/dx));if(!(dt>0&&t+dt>t))throw new ArithmeticException("Шаг");for(int i=0;i<n;i++){int lo=i*3,ro=((i+1)%n)*3;fluxInto(u,lo,gamma,fl);fluxInto(u,ro,gamma,fr);double s=Math.max(speed(u,lo,gamma),speed(u,ro,gamma)),vl=u[lo+1]/u[lo],vr=u[ro+1]/u[ro],tl=pressure(u,lo,gamma)/u[lo]/gasConstant,tr=pressure(u,ro,gamma)/u[ro]/gasConstant;double tau=4*viscosity/3*(vr-vl)/dx,heat=conductivity*(tr-tl)/dx;for(int k=0;k<3;k++)f[lo+k]=Физика.конечное(.5*fl[k]+.5*fr[k]-.5*s*(u[ro+k]-u[lo+k]));f[lo+1]-=tau;f[lo+2]-=tau*(.5*vl+.5*vr)+heat;}double ratio=dt/dx;for(int i=0;i<n;i++){int o=i*3,po=((i+n-1)%n)*3;for(int k=0;k<3;k++)u[o+k]=Физика.конечное(u[o+k]-ratio*(f[o+k]-f[po+k]));pressure(u,o,gamma);}t=dt==duration-t?duration:t+dt;}
        for(int i=0;i<n;i++){int o=i*3;double p=pressure(u,o,gamma);u[o+1]/=u[o];u[o+2]=p;}return new Матрица(n,3,u);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица navierStokes1D(Матрица initial, double dx, double duration, double gamma, double gasConstant, double viscosity, double conductivity, double cfl, int maxSteps) { return навье_стокс1D(initial, dx, duration, gamma, gasConstant, viscosity, conductivity, cfl, maxSteps); }
}
