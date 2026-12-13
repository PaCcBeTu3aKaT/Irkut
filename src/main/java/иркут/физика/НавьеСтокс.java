package иркут.физика;

public final class НавьеСтокс {
    private НавьеСтокс() {}
    private static double finite(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечное состояние жидкости");return x;}
    private static int size(int nx,int ny,double dx,double dy){if(nx<3||ny<3||(long)nx*ny>Integer.MAX_VALUE||!(dx>0&&dy>0&&Double.isFinite(dx)&&Double.isFinite(dy))||!(1/dx/dx>0&&1/dy/dy>0&&Double.isFinite(1/dx/dx+1/dy/dy)))throw new IllegalArgumentException("Сетка жидкости");return nx*ny;}
    private static double[] data(double[] a,int n){return иркут.наука.внутреннее.Ядро.copyFinite(a,n,"Неконечное состояние жидкости");}
    private static int left(int k,int nx){return k%nx==0?k+nx-1:k-1;}
    private static int right(int k,int nx){return k%nx==nx-1?k-nx+1:k+1;}
    private static int down(int k,int nx,int n){return k<nx?k+n-nx:k-nx;}
    private static int up(int k,int nx,int n){return k>=n-nx?k-n+nx:k+nx;}
    private static double[] div(int nx,int n,double dx,double dy,double[] u,double[] v){double[] d=new double[n];for(int k=0;k<n;k++)d[k]=finite((u[k]-u[left(k,nx)])/dx+(v[k]-v[down(k,nx,n)])/dy);return d;}
    public static double[] дивергенция(int nx,int ny,double dx,double dy,double[] u,double[] v){int n=size(nx,ny,dx,dy);return div(nx,n,dx,dy,data(u,n),data(v,n));}
    public static double[] divergence(int nx,int ny,double dx,double dy,double[] u,double[] v){return дивергенция(nx,ny,dx,dy,u,v);}
    private static double max(double[] a){return иркут.наука.внутреннее.Ядро.maxAbs(a);}
    private static void center(double[] a){иркут.наука.внутреннее.Ядро.center(a,"Неконечное состояние жидкости");}
    private static double dot(double[] a,double[] b){double s=0;for(int k=0;k<a.length;k++)s+=a[k]*b[k];return finite(s);}
    private static void lap(int nx,int n,double ax,double ay,double[] x,double[] y){for(int k=0;k<n;k++)y[k]=finite(ax*((x[k]-x[left(k,nx)])+(x[k]-x[right(k,nx)]))+ay*((x[k]-x[down(k,nx,n)])+(x[k]-x[up(k,nx,n)])));}
    private static double[] project(int nx,int n,double dx,double dy,double[] u,double[] v,double tol,int limit){
        double[] rhs=div(nx,n,dx,dy,u,v);for(int k=0;k<n;k++)rhs[k]=-rhs[k];center(rhs);
        double[] phi=new double[n],r=rhs.clone(),p=r.clone(),ap=new double[n];double rr=dot(r,r);boolean converged=max(r)<=tol*0.5;
        for(int it=0;!converged&&it<limit;it++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            lap(nx,n,1/dx/dx,1/dy/dy,p,ap);double den=dot(p,ap);if(!(den>0))throw new ArithmeticException("Решатель давления вырожден");double alpha=finite(rr/den);for(int k=0;k<n;k++){phi[k]=finite(phi[k]+alpha*p[k]);r[k]=finite(r[k]-alpha*ap[k]);}center(r);
            if(max(r)<=tol*0.5){converged=true;break;}double next=dot(r,r),beta=finite(next/rr);for(int k=0;k<n;k++)p[k]=finite(r[k]+beta*p[k]);rr=next;
        }
        if(!converged)throw new ArithmeticException("Решатель давления не сошёлся");center(phi);
        for(int k=0;k<n;k++){u[k]=finite(u[k]-(phi[right(k,nx)]-phi[k])/dx);v[k]=finite(v[k]-(phi[up(k,nx,n)]-phi[k])/dy);}
        if(max(div(nx,n,dx,dy,u,v))>tol)throw new ArithmeticException("Дивергенция после проекции превышает точность");return phi;
    }
    private static double adv(double w,double c,double l,double r,double h){return w>=0?w*(c-l)/h:w*(r-c)/h;}
    public static double[][] несжимаемая(int nx,int ny,double dx,double dy,double density,double viscosity,double dt,int steps,double[] initialU,double[] initialV,double tolerance,int pressureIterations){
        int n=size(nx,ny,dx,dy);if(!(density>0&&Double.isFinite(density)&&viscosity>=0&&Double.isFinite(viscosity)&&dt>0&&Double.isFinite(dt)&&tolerance>0&&Double.isFinite(tolerance))||steps<0||pressureIterations<1)throw new IllegalArgumentException("Параметры жидкости");
        double[] u=data(initialU,n),v=data(initialV,n),pressure=new double[n];if(max(div(nx,n,dx,dy,u,v))>tolerance)throw new IllegalArgumentException("Начальное поле должно быть несжимаемым");
        double ax=viscosity/dx/dx,ay=viscosity/dy/dy;
        for(int step=0;step<steps;step++){
            if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            if(!(dt*(max(u)/dx+max(v)/dy+2*(ax+ay))<=1))throw new IllegalArgumentException("Нарушена граница устойчивости CFL");
            double[] a=new double[n],b=new double[n];
            for(int k=0;k<n;k++){
                int l=left(k,nx),r=right(k,nx),d=down(k,nx,n),s=up(k,nx,n);
                double vu=(v[k]+v[r]+v[d]+v[down(r,nx,n)])/4,uv=(u[k]+u[l]+u[s]+u[left(s,nx)])/4;
                a[k]=finite(u[k]+dt*(-adv(u[k],u[k],u[l],u[r],dx)-adv(vu,u[k],u[d],u[s],dy)+ax*((u[l]-u[k])+(u[r]-u[k]))+ay*((u[d]-u[k])+(u[s]-u[k]))));
                b[k]=finite(v[k]+dt*(-adv(uv,v[k],v[l],v[r],dx)-adv(v[k],v[k],v[d],v[s],dy)+ax*((v[l]-v[k])+(v[r]-v[k]))+ay*((v[d]-v[k])+(v[s]-v[k]))));
            }
            pressure=project(nx,n,dx,dy,a,b,tolerance,pressureIterations);for(int k=0;k<n;k++)pressure[k]=finite(pressure[k]/dt*density);u=a;v=b;
        }
        return new double[][]{u,v,pressure};
    }
    public static double[][] incompressible(int nx,int ny,double dx,double dy,double density,double viscosity,double dt,int steps,double[] u,double[] v,double tolerance,int pressureIterations){return несжимаемая(nx,ny,dx,dy,density,viscosity,dt,steps,u,v,tolerance,pressureIterations);}
    private static void sameShape(иркут.математика.Матрица u,иркут.математика.Матрица v){if(u.строки()!=v.строки()||u.столбцы()!=v.столбцы())throw new IllegalArgumentException("Размеры полей");}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.Матрица дивергенция(иркут.математика.Матрица u,иркут.математика.Матрица v,double dx,double dy){sameShape(u,v);return new иркут.математика.Матрица(u.строки(),u.столбцы(),дивергенция(u.столбцы(),u.строки(),dx,dy,u.данные(),v.данные()));}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static иркут.математика.Матрица divergence(иркут.математика.Матрица u,иркут.математика.Матрица v,double dx,double dy){return дивергенция(u,v,dx,dy);}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static СостояниеЖидкости несжимаемая(иркут.математика.Матрица u,иркут.математика.Матрица v,double dx,double dy,double density,double viscosity,double dt,int steps,double tolerance,int pressureIterations){sameShape(u,v);int ny=u.строки(),nx=u.столбцы();double[][] a=несжимаемая(nx,ny,dx,dy,density,viscosity,dt,steps,u.данные(),v.данные(),tolerance,pressureIterations);return new СостояниеЖидкости(new иркут.математика.Матрица(ny,nx,a[0]),new иркут.математика.Матрица(ny,nx,a[1]),new иркут.математика.Матрица(ny,nx,a[2]));}
    @иркут.рантайм.IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static СостояниеЖидкости incompressible(иркут.математика.Матрица u,иркут.математика.Матрица v,double dx,double dy,double density,double viscosity,double dt,int steps,double tolerance,int pressureIterations){return несжимаемая(u,v,dx,dy,density,viscosity,dt,steps,tolerance,pressureIterations);}
}
