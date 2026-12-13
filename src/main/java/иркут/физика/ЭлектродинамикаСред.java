package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;

public final class ЭлектродинамикаСред {
    private ЭлектродинамикаСред() {}
    private static int shift(int i,int k,int sign,int[] shape,int[] stride){int x=i/stride[k]%shape[k];return i+(Math.floorMod(x+sign,shape[k])-x)*stride[k];}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюция(Матрица initial, Матрица material, Матрица source, int nx, int ny, int nz, double dx, double dy, double dz, double dt, int steps) {
        if(nx<2||ny<2||nz<2||steps<0)throw new IllegalArgumentException("Сетка");int n=Math.multiplyExact(Math.multiplyExact(nx,ny),nz);if(initial.rows()!=n||initial.cols()!=6||material.rows()!=n||material.cols()!=9||source.rows()!=n||source.cols()!=3)throw new IllegalArgumentException("Размер полей");
        double[] a={Физика.c*Физика.положительное(dt)/Физика.положительное(dx),Физика.c*dt/Физика.положительное(dy),Физика.c*dt/Физика.положительное(dz)};double[] u=initial.data(),m=material.data(),j=source.data();double emin=Double.POSITIVE_INFINITY,mmin=emin;for(int i=0;i<n;i++){int uo=i*6,mo=i*9,jo=i*3;for(int k=0;k<6;k++)Физика.конечное(u[uo+k]);for(int k=0;k<3;k++){emin=Math.min(emin,Физика.положительное(m[mo+k]));mmin=Math.min(mmin,Физика.положительное(m[mo+k+3]));if(m[mo+k+6]<0)throw new IllegalArgumentException("Проводимость");Физика.конечное(m[mo+k+6]);Физика.конечное(j[jo+k]);}}if(Math.hypot(Math.hypot(a[0],a[1]),a[2])/Math.sqrt(emin)/Math.sqrt(mmin)>1)throw new IllegalArgumentException("CFL");int[] shape={nx,ny,nz},stride={1,nx,nx*ny};
        for(int s=0;s<steps;s++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();for(int i=0;i<n;i++){int uo=i*6;for(int k=0;k<3;k++){int p=(k+1)%3,q=(k+2)%3,up=shift(i,p,1,shape,stride)*6,uq=shift(i,q,1,shape,stride)*6;u[uo+k+3]-=a[p]*(u[up+q]-u[uo+q])-a[q]*(u[uq+p]-u[uo+p]);}}
            for(int i=0;i<n;i++){int uo=i*6,mo=i*9,jo=i*3;for(int k=0;k<3;k++){int p=(k+1)%3,q=(k+2)%3,ip=shift(i,p,-1,shape,stride),iq=shift(i,q,-1,shape,stride),ipu=ip*6,ipm=ip*9,iqu=iq*6,iqm=iq*9;double curl=a[p]*(u[uo+q+3]/m[mo+q+3]-u[ipu+q+3]/m[ipm+q+3])-a[q]*(u[uo+p+3]/m[mo+p+3]-u[iqu+p+3]/m[iqm+p+3]);double eps=m[mo+k],d=Физика.конечное(dt*m[mo+k+6]/eps/2);u[uo+k]=Физика.конечное((u[uo+k]*(1-d)+(curl-dt*j[jo+k])/eps)/(1+d));}}for(double v:u)Физика.конечное(v);
        }return new Матрица(n,6,u);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolve(Матрица initial, Матрица material, Матрица source, int nx, int ny, int nz, double dx, double dy, double dz, double dt, int steps) { return эволюция(initial, material, source, nx, ny, nz, dx, dy, dz, dt, steps); }
}
