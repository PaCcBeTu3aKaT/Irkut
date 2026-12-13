package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.BigInteger;

public final class ГазоваяДинамика3D {
    private ГазоваяДинамика3D() {}
    private static double pressure(double[] u,int o,double g){double r=u[o],p=(g-1)*(u[o+4]-.5*(u[o+1]*(u[o+1]/r)+u[o+2]*(u[o+2]/r)+u[o+3]*(u[o+3]/r)));if(!(r>0&&p>0&&Double.isFinite(p)))throw new ArithmeticException("Неположительная плотность или давление");return p;}
    private static double speed(double[] u,int o,double g,int axis){return иркут.наука.внутреннее.Ядро.soundSignalSpeed(u[o+axis]/u[o],g,pressure(u,o,g),u[o]);}
    private static void flux(double[] u,int oa,double[] ub,int ob,int reflectAxis,double g,int axis,double[] out){
        double pa=pressure(u,oa,g),pb=pressure(ub,ob,g),va=u[oa+axis]/u[oa],vb=(reflectAxis==axis?-ub[ob+axis]:ub[ob+axis])/ub[ob];
        double sa=speed(u,oa,g,axis),sb=иркут.наука.внутреннее.Ядро.soundSignalSpeed(vb,g,pb,ub[ob]),s=Math.max(sa,sb);
        for(int k=0;k<5;k++){double ak=u[oa+k],bk=k==reflectAxis?-ub[ob+k]:ub[ob+k];double fa=k==4?(ak+pa)*va:ak*va+(k==axis?pa:0),fb=k==4?(bk+pb)*vb:bk*vb+(k==axis?pb:0);out[k]=.5*fa+.5*fb-.5*s*(bk-ak);}
    }
    private static int shift(int i,int axis,int dir,int[] shape,int[] stride,int[] boundary){int x=i/stride[axis]%shape[axis],y=x+dir;if(y<0||y>=shape[axis]){if(boundary[axis]==0)y=Math.floorMod(y,shape[axis]);else y=x;}return i+(y-x)*stride[axis];}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эйлер3D(Матрица initial, int nx, int ny, int nz, double dx, double dy, double dz, double duration, double gamma, double cfl, Вектор boundaries, int maxSteps) {
        if(nx<2||ny<2||nz<2||initial.rows()!=Math.multiplyExact(Math.multiplyExact(nx,ny),nz)||initial.cols()!=5||maxSteps<1||!(gamma>1&&Double.isFinite(gamma)&&cfl>0&&cfl<=.5)||boundaries.size()!=3)throw new IllegalArgumentException("Параметры сетки");
        double[] spacing={Физика.положительное(dx),Физика.положительное(dy),Физика.положительное(dz)};Физика.неотрицательное(duration);int[] shape={nx,ny,nz},stride={1,nx,nx*ny},bc=new int[3];for(int d=0;d<3;d++){double b=boundaries.get(d);if(b<0||b>2||b!=(int)b)throw new IllegalArgumentException("Граница: 0 периодическая, 1 выход, 2 отражение");bc[d]=(int)b;}
        int n=initial.rows();double[] u=initial.data(),next=new double[u.length];for(int i=0;i<n;i++){int o=i*5;double r=Физика.положительное(u[o]),p=Физика.положительное(u[o+4]),q=0;for(int d=1;d<=3;d++){double v=Физика.конечное(u[o+d]);q+=v*v;u[o+d]=r*v;}u[o+4]=p/(gamma-1)+.5*r*q;pressure(u,o,gamma);}
        double[] lo=new double[5],hi=new double[5];double t=0;int step=0;
        while(t<duration){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();if(step++>=maxSteps)throw new ArithmeticException("Лимит шагов");double rate=0;for(int d=0;d<3;d++){double amax=0;for(int i=0;i<n;i++)amax=Math.max(amax,speed(u,i*5,gamma,d+1));rate+=amax/spacing[d];}double dt=Math.min(duration-t,cfl/rate);if(!(dt>0&&t+dt>t))throw new ArithmeticException("Шаг ниже точности");
            for(int i=0;i<n;i++){int o=i*5;System.arraycopy(u,o,next,o,5);for(int d=0;d<3;d++){int l=shift(i,d,-1,shape,stride,bc),r=shift(i,d,1,shape,stride,bc);if(l==i&&bc[d]==2){double pa=pressure(u,o,gamma),va=-u[o+d+1]/u[o],vb=-va,s=Math.max(speed(u,o,gamma,d+1),иркут.наука.внутреннее.Ядро.soundSignalSpeed(vb,gamma,pa,u[o]));for(int k=0;k<5;k++){double ak=k==d+1?-u[o+k]:u[o+k],bk=u[o+k];double fa=k==4?(ak+pa)*va:ak*va+(k==d+1?pa:0),fb=k==4?(bk+pa)*vb:bk*vb+(k==d+1?pa:0);lo[k]=.5*fa+.5*fb-.5*s*(bk-ak);}}else flux(u,l*5,u,o,-1,gamma,d+1,lo);flux(u,o,u,r*5,r==i&&bc[d]==2?d+1:-1,gamma,d+1,hi);for(int k=0;k<5;k++)next[o+k]-=dt/spacing[d]*(hi[k]-lo[k]);}for(int k=0;k<5;k++)Физика.конечное(next[o+k]);pressure(next,o,gamma);}
            double[] sw=u;u=next;next=sw;t=dt==duration-t?duration:t+dt;
        }for(int i=0;i<n;i++){int o=i*5;double p=pressure(u,o,gamma);for(int k=1;k<=3;k++)u[o+k]/=u[o];u[o+4]=p;}return new Матрица(n,5,u);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица euler3D(Матрица initial, int nx, int ny, int nz, double dx, double dy, double dz, double duration, double gamma, double cfl, Вектор boundaries, int maxSteps) { return эйлер3D(initial, nx, ny, nz, dx, dy, dz, duration, gamma, cfl, boundaries, maxSteps); }
}
