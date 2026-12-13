package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class АкустическаяДинамика {
    private АкустическаяДинамика() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица волна1D(Матрица initial, Вектор density, Вектор bulk, double dx, double dt, int steps) { int n=initial.rows();if(n<2||initial.cols()!=2||density.size()!=n||bulk.size()!=n||steps<0)throw new IllegalArgumentException("Размер");Физика.положительное(dx);Физика.положительное(dt);double[] den=density.data(),blk=bulk.data();double minR=Double.POSITIVE_INFINITY,maxK=0;for(int i=0;i<n;i++){minR=Math.min(minR,Физика.положительное(den[i]));maxK=Math.max(maxK,Физика.положительное(blk[i]));}if(!(Math.sqrt(maxK)/Math.sqrt(minR)*dt/dx<=1))throw new IllegalArgumentException("CFL");double[] out=initial.data(),a=new double[n],b=new double[n];for(int i=0;i<n;i++){out[i*2]=Физика.конечное(out[i*2]);out[i*2+1]=Физика.конечное(out[i*2+1]);a[i]=dt/dx/(.5*den[i]+.5*den[(i+1)%n]);b[i]=dt/dx*blk[i];}for(int s=0;s<steps;s++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();for(int i=0;i<n;i++)out[i*2+1]=Физика.конечное(out[i*2+1]-a[i]*(out[((i+1)%n)*2]-out[i*2]));for(int i=0;i<n;i++)out[i*2]=Физика.конечное(out[i*2]-b[i]*(out[i*2+1]-out[((i+n-1)%n)*2+1]));}return new Матрица(n,2,out); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица wave1D(Матрица initial, Вектор density, Вектор bulk, double dx, double dt, int steps) { return волна1D(initial, density, bulk, dx, dt, steps); }
}
