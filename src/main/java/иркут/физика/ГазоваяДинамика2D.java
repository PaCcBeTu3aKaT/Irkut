package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.Матрица;
import иркут.математика.Вектор;

public final class ГазоваяДинамика2D {
    private ГазоваяДинамика2D() {}
    private static double pressure(double[] u,int off,double g){double p=(g-1)*(u[off+3]-.5*(u[off+1]*(u[off+1]/u[off])+u[off+2]*(u[off+2]/u[off])));if(!(u[off]>0&&p>0&&Double.isFinite(p)))throw new ArithmeticException("Неположительная плотность или давление");return p;}
    private static double speed(double[] u,int off,double g,int axis){return иркут.наука.внутреннее.Ядро.soundSignalSpeed(u[off+axis]/u[off],g,pressure(u,off,g),u[off]);}
    private static void flux(double[] u,int aOff,int bOff,double g,int axis,double[] out){double pa=pressure(u,aOff,g),pb=pressure(u,bOff,g),va=u[aOff+axis]/u[aOff],vb=u[bOff+axis]/u[bOff],s=Math.max(speed(u,aOff,g,axis),speed(u,bOff,g,axis));for(int k=0;k<4;k++){double ak=u[aOff+k],bk=u[bOff+k],fa=k==3?(u[aOff+3]+pa)*va:ak*va+(k==axis?pa:0),fb=k==3?(u[bOff+3]+pb)*vb:bk*vb+(k==axis?pb:0);out[k]=.5*fa+.5*fb-.5*s*(bk-ak);}}
    private static int cell(int x,int y,int nx,int ny,boolean periodic){if(periodic){x=Math.floorMod(x,nx);y=Math.floorMod(y,ny);}else{x=Math.max(0,Math.min(nx-1,x));y=Math.max(0,Math.min(ny-1,y));}return y*nx+x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эйлер2D(Матрица initial, int nx, int ny, double dx, double dy, double duration, double gamma, double cfl, boolean periodic, int maxSteps) {
        if(nx<2||ny<2||initial.rows()!=Math.multiplyExact(nx,ny)||initial.cols()!=4||maxSteps<1||!(gamma>1&&Double.isFinite(gamma)&&cfl>0&&cfl<=.5))throw new IllegalArgumentException("Параметры сетки");
        Физика.положительное(dx);Физика.положительное(dy);Физика.неотрицательное(duration);
        int n=initial.rows();double[] u=initial.data(),next=new double[u.length];
        for(int i=0;i<n;i++){int o=i*4;double r=Физика.положительное(u[o]),vx=Физика.конечное(u[o+1]),vy=Физика.конечное(u[o+2]),p=Физика.положительное(u[o+3]);u[o+1]=r*vx;u[o+2]=r*vy;u[o+3]=p/(gamma-1)+.5*r*(vx*vx+vy*vy);pressure(u,o,gamma);}
        double[] left=new double[4],right=new double[4],bottom=new double[4],top=new double[4];double t=0;int step=0;
        while(t<duration){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();if(step++>=maxSteps)throw new ArithmeticException("Лимит шагов");double ax=0,ay=0;for(int i=0;i<n;i++){int o=i*4;ax=Math.max(ax,speed(u,o,gamma,1));ay=Math.max(ay,speed(u,o,gamma,2));}double dt=Math.min(duration-t,cfl/(ax/dx+ay/dy));if(!(dt>0&&t+dt>t))throw new ArithmeticException("Шаг ниже точности");
            for(int y=0;y<ny;y++)for(int x=0;x<nx;x++){int i=y*nx+x,o=i*4;flux(u,cell(x-1,y,nx,ny,periodic)*4,o,gamma,1,left);flux(u,o,cell(x+1,y,nx,ny,periodic)*4,gamma,1,right);flux(u,cell(x,y-1,nx,ny,periodic)*4,o,gamma,2,bottom);flux(u,o,cell(x,y+1,nx,ny,periodic)*4,gamma,2,top);for(int k=0;k<4;k++)next[o+k]=Физика.конечное(u[o+k]-dt/dx*(right[k]-left[k])-dt/dy*(top[k]-bottom[k]));pressure(next,o,gamma);}
            double[] swap=u;u=next;next=swap;t=dt==duration-t?duration:t+dt;
        }for(int i=0;i<n;i++){int o=i*4;double p=pressure(u,o,gamma);u[o+1]/=u[o];u[o+2]/=u[o];u[o+3]=p;}return new Матрица(n,4,u);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица euler2D(Матрица initial, int nx, int ny, double dx, double dy, double duration, double gamma, double cfl, boolean periodic, int maxSteps) { return эйлер2D(initial, nx, ny, dx, dy, duration, gamma, cfl, periodic, maxSteps); }
}
