package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ДисперсионноеПоле {

    private ДисперсионноеПоле() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица дебай1D(Матрица initial, double epsStatic, double epsInfinite, double tau, double dx, double dt, int steps) {
        int n=initial.rows();if(n<2||initial.cols()!=3||steps<0)throw new IllegalArgumentException("Размер");Физика.положительное(epsInfinite);Физика.положительное(tau);Физика.положительное(dx);Физика.положительное(dt);if(!(epsStatic>=epsInfinite&&Double.isFinite(epsStatic))||!(Физика.c/Math.sqrt(epsInfinite)*dt/dx<=1))throw new IllegalArgumentException("CFL/проницаемость");double[] a=initial.data();for(double x:a)Физика.конечное(x);double ei=Физика.eps0*epsInfinite,delta=Физика.eps0*(epsStatic-epsInfinite);double h=dt/dx/Физика.mu0,g=dt/dx,r=-Math.expm1(-dt/tau);for(int t=0;t<steps;t++){СеткаРасчёта.cancel();for(int i=0;i<n;i++)a[i*3+1]=Физика.конечное(a[i*3+1]-h*(a[((i+1)%n)*3]-a[i*3]));for(int i=0;i<n;i++){int o=i*3;double D=ei*a[o]+a[o+2]-g*(a[o+1]-a[((i+n-1)%n)*3+1]);double P=(1-r)*a[o+2]+r*delta*D/ei;P/=1+r*delta/ei;a[o+2]=Физика.конечное(P);a[o]=Физика.конечное((D-P)/ei);}}return new Матрица(n,3,a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица debye1D(Матрица initial, double epsStatic, double epsInfinite, double tau, double dx, double dt, int steps) { return дебай1D(initial, epsStatic, epsInfinite, tau, dx, dt, steps); }
}
