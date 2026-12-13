package иркут.физика;

public final class НавьеСтокс3D {
    private НавьеСтокс3D() {}
    private static double finite(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечное поле жидкости");return x;}
    private static int size(int nx,int ny,int nz,double dx,double dy,double dz){
        if(nx<3||ny<3||nz<3||!(dx>0&&dy>0&&dz>0&&Double.isFinite(dx)&&Double.isFinite(dy)&&Double.isFinite(dz)))throw new IllegalArgumentException("Сетка жидкости");
        for(double h:new double[]{dx,dy,dz})if(!(1/h/h>0&&Double.isFinite(1/h/h)))throw new IllegalArgumentException("Шаг сетки");
        return Math.multiplyExact(Math.multiplyExact(nx,ny),nz);
    }
    private static double[] data(double[] a,int n){return иркут.наука.внутреннее.Ядро.copyFinite(a,n,"Неконечное поле жидкости");}
    private static int neighbor(int k,int axis,int dir,int[] shape,int[] stride){int c=k/stride[axis]%shape[axis];return k+stride[axis]*(dir==1?(c==shape[axis]-1?1-shape[axis]:1):(c==0?shape[axis]-1:-1));}
    private static double[] div(double[][] u,int[] shape,int[] stride,double[] h){double[] d=new double[u[0].length];for(int k=0;k<d.length;k++){double x=0;for(int a=0;a<3;a++)x+=(u[a][k]-u[a][neighbor(k,a,-1,shape,stride)])/h[a];d[k]=finite(x);}return d;}
    public static double[] дивергенция(int nx,int ny,int nz,double dx,double dy,double dz,double[] u,double[] v,double[] w){int n=size(nx,ny,nz,dx,dy,dz);return div(new double[][]{data(u,n),data(v,n),data(w,n)},new int[]{nx,ny,nz},new int[]{1,nx,nx*ny},new double[]{dx,dy,dz});}
    public static double[] divergence(int nx,int ny,int nz,double dx,double dy,double dz,double[] u,double[] v,double[] w){return дивергенция(nx,ny,nz,dx,dy,dz,u,v,w);}
    private static double max(double[] a){return иркут.наука.внутреннее.Ядро.maxAbs(a);}
    private static void center(double[] a){иркут.наука.внутреннее.Ядро.center(a,"Неконечное поле жидкости");}
    private static double dot(double[] a,double[] b){double s=0;for(int k=0;k<a.length;k++)s=Math.fma(a[k],b[k],s);return finite(s);}
    private static void lap(double[] x,double[] y,int[] shape,int[] stride,double[] inv2){for(int k=0;k<x.length;k++){double z=0;for(int a=0;a<3;a++)z+=inv2[a]*((x[k]-x[neighbor(k,a,-1,shape,stride)])+(x[k]-x[neighbor(k,a,1,shape,stride)]));y[k]=finite(z);}}
    private static double[] project(double[][] u,int[] shape,int[] stride,double[] h,double tolerance,int limit){
        int n=u[0].length;double[] r=div(u,shape,stride,h);for(int k=0;k<n;k++)r[k]=-r[k];center(r);
        double[] p=r.clone(),phi=new double[n],ap=new double[n],inv2={1/h[0]/h[0],1/h[1]/h[1],1/h[2]/h[2]};double rr=dot(r,r);int it=0;
        while(max(r)>tolerance*.5&&it++<limit){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            lap(p,ap,shape,stride,inv2);double den=dot(p,ap);if(!(den>0))throw new ArithmeticException("Вырожденный решатель давления");double alpha=finite(rr/den);
            for(int k=0;k<n;k++){phi[k]=finite(phi[k]+alpha*p[k]);r[k]=finite(r[k]-alpha*ap[k]);}center(r);
            if(max(r)<=tolerance*.5)break;
            double next=dot(r,r),beta=finite(next/rr);for(int k=0;k<n;k++)p[k]=finite(r[k]+beta*p[k]);rr=next;
        }
        if(max(r)>tolerance*.5)throw new ArithmeticException("Не сошёлся решатель давления");center(phi);
        for(int a=0;a<3;a++)for(int k=0;k<n;k++)u[a][k]=finite(u[a][k]-(phi[neighbor(k,a,1,shape,stride)]-phi[k])/h[a]);
        if(max(div(u,shape,stride,h))>tolerance)throw new ArithmeticException("Дивергенция после проекции");return phi;
    }
    public static double[][] несжимаемая(int nx,int ny,int nz,double dx,double dy,double dz,double density,double viscosity,double dt,int steps,double[] initialU,double[] initialV,double[] initialW,double tolerance,int pressureIterations){
        int n=size(nx,ny,nz,dx,dy,dz);
        if(!(density>0&&Double.isFinite(density)&&viscosity>=0&&Double.isFinite(viscosity)&&dt>0&&Double.isFinite(dt)&&tolerance>0&&Double.isFinite(tolerance))||steps<0||pressureIterations<1)throw new IllegalArgumentException("Параметры жидкости");
        int[] shape={nx,ny,nz},stride={1,nx,nx*ny};double[] h={dx,dy,dz},nu={viscosity/dx/dx,viscosity/dy/dy,viscosity/dz/dz};
        double[][] u={data(initialU,n),data(initialV,n),data(initialW,n)};double[] pressure=new double[n];
        if(max(div(u,shape,stride,h))>tolerance)throw new IllegalArgumentException("Начальное поле должно быть несжимаемым");
        for(int step=0;step<steps;step++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            double cfl=0;for(int a=0;a<3;a++)cfl+=max(u[a])/h[a]+2*nu[a];if(!(dt*cfl<=1))throw new IllegalArgumentException("Нарушена граница устойчивости CFL");
            double[][] next=new double[3][n];
            for(int a=0;a<3;a++)for(int k=0;k<n;k++){
                double c=u[a][k],rhs=0;
                for(int b=0;b<3;b++){
                    int lo=neighbor(k,b,-1,shape,stride),hi=neighbor(k,b,1,shape,stride);double l=u[a][lo],r=u[a][hi];double adv=c;
                    if(a!=b){int ka=neighbor(k,a,1,shape,stride);adv=.25*u[b][k]+.25*u[b][ka]+.25*u[b][lo]+.25*u[b][neighbor(ka,b,-1,shape,stride)];}
                    rhs-=adv>=0?adv*(c-l)/h[b]:adv*(r-c)/h[b];rhs+=nu[b]*((l-c)+(r-c));
                }
                next[a][k]=finite(c+dt*rhs);
            }
            pressure=project(next,shape,stride,h,tolerance,pressureIterations);for(int k=0;k<n;k++)pressure[k]=finite(pressure[k]/dt*density);u=next;
        }
        return new double[][]{u[0],u[1],u[2],pressure};
    }
    public static double[][] incompressible(int nx,int ny,int nz,double dx,double dy,double dz,double density,double viscosity,double dt,int steps,double[] u,double[] v,double[] w,double tolerance,int pressureIterations){return несжимаемая(nx,ny,nz,dx,dy,dz,density,viscosity,dt,steps,u,v,w,tolerance,pressureIterations);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.Матрица несжимаемая(int nx,int ny,int nz,double dx,double dy,double dz,double density,double viscosity,double dt,int steps,иркут.математика.Вектор u,иркут.математика.Вектор v,иркут.математика.Вектор w,double tolerance,int pressureIterations){
        double[][] state=несжимаемая(nx,ny,nz,dx,dy,dz,density,viscosity,dt,steps,u.данные(),v.данные(),w.данные(),tolerance,pressureIterations);
        int n=state[0].length;double[] flat=new double[Math.multiplyExact(4,n)];for(int i=0;i<4;i++)System.arraycopy(state[i],0,flat,i*n,n);
        return new иркут.математика.Матрица(4,n,flat);
    }
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.Матрица incompressible(int nx,int ny,int nz,double dx,double dy,double dz,double density,double viscosity,double dt,int steps,иркут.математика.Вектор u,иркут.математика.Вектор v,иркут.математика.Вектор w,double tolerance,int pressureIterations){return несжимаемая(nx,ny,nz,dx,dy,dz,density,viscosity,dt,steps,u,v,w,tolerance,pressureIterations);}
}
