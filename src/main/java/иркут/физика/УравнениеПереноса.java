package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
public final class УравнениеПереноса {
    private УравнениеПереноса() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(Вектор initial, double velocity, double dx, double dt, int steps) { if(!(dx>0&&dt>=0&&Double.isFinite(dx+dt)&&Double.isFinite(velocity))||steps<0)throw new IllegalArgumentException();double c=Math.abs(velocity)*dt/dx;if(!(c<=1))throw new IllegalArgumentException("CFL");double[] a=initial.data();for(int k=0;k<steps;k++){double[] b=new double[a.length];for(int i=0;i<a.length;i++){int j=velocity>=0?(i+a.length-1)%a.length:(i+1)%a.length;b[i]=(1-c)*a[i]+c*a[j];}a=b;}return new Вектор(a); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(Вектор initial, double velocity, double dx, double dt, int steps) { return evolve(initial, velocity, dx, dt, steps); }
}
