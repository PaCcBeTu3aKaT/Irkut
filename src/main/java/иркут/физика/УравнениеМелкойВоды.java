package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class УравнениеМелкойВоды {
    private УравнениеМелкойВоды() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolve(Матрица initial, double gravity, double dx, double dt, int steps) { if(initial.cols()!=2||!(gravity>0&&dx>0&&dt>=0&&Double.isFinite(gravity+dx+dt))||steps<0)throw new IllegalArgumentException();int n=initial.rows();double[] a=initial.data(),speed=new double[n],f=new double[n*2];for(int t=0;t<=steps;t++){for(int i=0;i<n;i++){int o=i*2;double h=a[o],q=a[o+1];if(!(h>0&&Double.isFinite(h)&&Double.isFinite(q)))throw new ArithmeticException();speed[i]=Math.abs(q/h)+Math.sqrt(gravity*h);if(dt/dx*speed[i]>.5&&t<steps)throw new IllegalArgumentException("CFL");}if(t==steps)break;for(int i=0;i<n;i++){int j=(i+1)%n,oi=i*2,oj=j*2;double h=a[oi],q=a[oi+1],k=a[oj],r=a[oj+1],s=Math.max(speed[i],speed[j]);f[oi]=.5*(q+r-s*(k-h));f[oi+1]=.5*(q*q/h+r*r/k+.5*gravity*(h*h+k*k)-s*(r-q));}for(int i=0;i<n;i++){int oi=i*2,op=((i+n-1)%n)*2;for(int j=0;j<2;j++)a[oi+j]-=dt/dx*(f[oi+j]-f[op+j]);}}return new Матрица(n,2,a); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюция(Матрица initial, double gravity, double dx, double dt, int steps) { return evolve(initial, gravity, dx, dt, steps); }
}
