package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class СкалярноеПоле {

    private СкалярноеПоле() {}
    private static double[] acc(double[] a,int n,int[] shape,int[] stride,Вектор spacing,double c,double w){double[] f=new double[n];for(int i=0;i<n;i++){double u0=a[i*2],q=-w*w*u0;for(int k=0;k<shape.length;k++){int j=СеткаРасчёта.neighbor(i,k,1,shape,stride)*2,l=СеткаРасчёта.neighbor(i,k,-1,shape,stride)*2;double v=c/spacing.get(k);q+=v*v*(a[j]-u0+a[l]-u0);}f[i]=Физика.конечное(q);}return f;}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица клейн_гордон(Матрица initial, Вектор sizes, Вектор spacing, double speed, double omega, double dt, int steps) {
        int n=initial.rows(),d=sizes.size();int[] shape=СеткаРасчёта.shape(sizes,n),stride=СеткаРасчёта.stride(shape);if(initial.cols()!=2||spacing.size()!=d||steps<0)throw new IllegalArgumentException("Размер");Физика.неотрицательное(speed);Физика.неотрицательное(omega);Физика.конечное(dt);double z=omega*dt/2;for(double dx:spacing.data())z=Math.hypot(z,speed*dt/Физика.положительное(dx));if(!(z<1))throw new IllegalArgumentException("Устойчивость Верле");double[] a=initial.data();for(double x:a)Физика.конечное(x);double[] f=acc(a,n,shape,stride,spacing,speed,omega);for(int t=0;t<steps;t++){СеткаРасчёта.cancel();for(int i=0;i<n;i++){int o=i*2;a[o+1]+=dt/2*f[i];a[o]=Физика.конечное(a[o]+dt*a[o+1]);}f=acc(a,n,shape,stride,spacing,speed,omega);for(int i=0;i<n;i++){int o=i*2;a[o+1]=Физика.конечное(a[o+1]+dt/2*f[i]);}}return new Матрица(n,2,a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица kleinGordon(Матрица initial, Вектор sizes, Вектор spacing, double speed, double omega, double dt, int steps) { return клейн_гордон(initial, sizes, spacing, speed, omega, dt, steps); }
    public static double дисперсия(Вектор waveNumber, Вектор spacing, double speed, double omega) {
        if(waveNumber.size()!=spacing.size())throw new IllegalArgumentException("Размер");Физика.неотрицательное(speed);double f=Физика.неотрицательное(omega);for(int k=0;k<spacing.size();k++){double dx=Физика.положительное(spacing.get(k));f=Math.hypot(f,2*speed*Math.sin(Физика.конечное(waveNumber.get(k))*dx/2)/dx);}return Физика.конечное(f);
    }
    public static double dispersion(Вектор waveNumber, Вектор spacing, double speed, double omega) { return дисперсия(waveNumber, spacing, speed, omega); }
}
