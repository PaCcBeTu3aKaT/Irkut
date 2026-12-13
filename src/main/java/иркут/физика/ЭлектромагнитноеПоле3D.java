package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.BigInteger;

public final class ЭлектромагнитноеПоле3D {
    private ЭлектромагнитноеПоле3D() {}
    private static int neighbor(int i,int axis,int sign,int[] shape,int[] stride){int x=i/stride[axis]%shape[axis];return i+(Math.floorMod(x+sign,shape[axis])-x)*stride[axis];}
    private static void validate(Матрица a,int nx,int ny,int nz){if(nx<2||ny<2||nz<2||a.rows()!=Math.multiplyExact(Math.multiplyExact(nx,ny),nz)||a.cols()!=6)throw new IllegalArgumentException("Размер сетки");for(double q:a.data())Физика.конечное(q);}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюция(Матрица initial, int nx, int ny, int nz, double dx, double dy, double dz, double dt, int steps) {
        validate(initial,nx,ny,nz);if(steps<0)throw new IllegalArgumentException("Шаги");double[] a={Физика.c*Физика.положительное(dt)/Физика.положительное(dx),Физика.c*dt/Физика.положительное(dy),Физика.c*dt/Физика.положительное(dz)};if(Math.hypot(Math.hypot(a[0],a[1]),a[2])>1)throw new IllegalArgumentException("Нарушено CFL");int[] shape={nx,ny,nz},stride={1,nx,nx*ny};int n=initial.rows();double[] u=initial.data();
        for(int s=0;s<steps;s++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();for(int i=0;i<n;i++){int o=i*6;for(int k=0;k<3;k++){int j=(k+1)%3,l=(k+2)%3,oj=neighbor(i,j,1,shape,stride)*6,ol=neighbor(i,l,1,shape,stride)*6;u[o+k+3]-=a[j]*(u[oj+l]-u[o+l])-a[l]*(u[ol+j]-u[o+j]);}}
            for(int i=0;i<n;i++){int o=i*6;for(int k=0;k<3;k++){int j=(k+1)%3,l=(k+2)%3,oj=neighbor(i,j,-1,shape,stride)*6,ol=neighbor(i,l,-1,shape,stride)*6;u[o+k]+=a[j]*(u[o+l+3]-u[oj+l+3])-a[l]*(u[o+j+3]-u[ol+j+3]);}}
            for(double q:u)Физика.конечное(q);
        }return new Матрица(n,6,u);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolve(Матрица initial, int nx, int ny, int nz, double dx, double dy, double dz, double dt, int steps) { return эволюция(initial, nx, ny, nz, dx, dy, dz, dt, steps); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор дивергенция(Матрица state, int nx, int ny, int nz, double dx, double dy, double dz) {
        validate(state,nx,ny,nz);double[] d={Физика.положительное(dx),Физика.положительное(dy),Физика.положительное(dz)},out=new double[2];int[] shape={nx,ny,nz},stride={1,nx,nx*ny};for(int i=0;i<state.rows();i++){double e=0,b=0;for(int k=0;k<3;k++){e+=(state.get(i,k)-state.get(neighbor(i,k,-1,shape,stride),k))/d[k];b+=(state.get(neighbor(i,k,1,shape,stride),k+3)-state.get(i,k+3))/d[k];}out[0]=Math.max(out[0],Math.abs(Физика.конечное(e)));out[1]=Math.max(out[1],Math.abs(Физика.конечное(b)));}return new Вектор(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор divergence(Матрица state, int nx, int ny, int nz, double dx, double dy, double dz) { return дивергенция(state, nx, ny, nz, dx, dy, dz); }
}
