package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.Матрица;
import иркут.математика.Вектор;

public final class ЭлектромагнитноеПоле2D {
    private ЭлектромагнитноеПоле2D() {}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюция(Матрица initial, int nx, int ny, double dx, double dy, double dt, int steps) {
        if(nx<2||ny<2||initial.rows()!=Math.multiplyExact(nx,ny)||initial.cols()!=3||steps<0)throw new IllegalArgumentException("Размер сетки");
        Физика.положительное(dx);Физика.положительное(dy);Физика.положительное(dt);double ax=Физика.c*dt/dx,ay=Физика.c*dt/dy;if(!(Math.hypot(ax,ay)<=1))throw new IllegalArgumentException("Нарушено условие Куранта");
        int n=initial.rows();double[] a=initial.data();for(double q:a)Физика.конечное(q);
        for(int s=0;s<steps;s++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();
            for(int y=0;y<ny;y++)for(int x=0;x<nx;x++){int o=(y*nx+x)*3,oy=(((y+1)%ny)*nx+x)*3,ox=(y*nx+(x+1)%nx)*3;a[o+1]-=ay*(a[oy]-a[o]);a[o+2]+=ax*(a[ox]-a[o]);}
            for(int y=0;y<ny;y++)for(int x=0;x<nx;x++){int o=(y*nx+x)*3,ox=(y*nx+(x+nx-1)%nx)*3,oy=(((y+ny-1)%ny)*nx+x)*3;a[o]+=ax*(a[o+2]-a[ox+2])-ay*(a[o+1]-a[oy+1]);Физика.конечное(a[o]);Физика.конечное(a[o+1]);Физика.конечное(a[o+2]);}
        }return new Матрица(n,3,a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolve(Матрица initial, int nx, int ny, double dx, double dy, double dt, int steps) { return эволюция(initial, nx, ny, dx, dy, dt, steps); }
    public static double дивергенция(Матрица state, int nx, int ny, double dx, double dy) {
        if(nx<2||ny<2||state.rows()!=Math.multiplyExact(nx,ny)||state.cols()!=3)throw new IllegalArgumentException("Размер сетки");Физика.положительное(dx);Физика.положительное(dy);double max=0;
        for(int y=0;y<ny;y++)for(int x=0;x<nx;x++){int i=y*nx+x;double div=(state.get(y*nx+(x+1)%nx,1)-state.get(i,1))/dx+(state.get(((y+1)%ny)*nx+x,2)-state.get(i,2))/dy;max=Math.max(max,Math.abs(Физика.конечное(div)));}return max;
    }
    public static double divergence(Матрица state, int nx, int ny, double dx, double dy) { return дивергенция(state, nx, ny, dx, dy); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюция_TE(Матрица initial,int nx,int ny,double dx,double dy,double dt,int steps){
        if(initial.cols()!=3)throw new IllegalArgumentException("Три компоненты поля");int n=initial.rows();double[] a=initial.data();for(int i=0;i<n;i++){a[i*3+1]=-a[i*3+1];a[i*3+2]=-a[i*3+2];}
        a=эволюция(new Матрица(n,3,a),nx,ny,dx,dy,dt,steps).data();for(int i=0;i<n;i++){a[i*3+1]=-a[i*3+1];a[i*3+2]=-a[i*3+2];}return new Матрица(n,3,a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolveTE(Матрица initial,int nx,int ny,double dx,double dy,double dt,int steps){return эволюция_TE(initial,nx,ny,dx,dy,dt,steps);}
}
