package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ВращательныйСпектр {
    private ВращательныйСпектр() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    public static double энергия(int j, double inertia) {
        finite(inertia);require(j>=0&&inertia>0);return result((1.054571817e-34/inertia)*1.054571817e-34*.5*j*(j+1.0));
    }
    public static double energy(int j, double inertia) { return энергия(j, inertia); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор населённости(int maximum, double inertia, double temperature) {
        finite(temperature,inertia);require(maximum>=0&&maximum<=1000000&&temperature>0&&inertia>0);double[] a=new double[maximum+1];double s=0;for(int j=0;j<=maximum;j++){a[j]=(2.0*j+1)*Math.exp(-energy(j,inertia)/(1.380649e-23*temperature));s+=a[j];}for(int j=0;j<=maximum;j++)a[j]/=s;return new Вектор(a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор populations(int maximum, double inertia, double temperature) { return населённости(maximum, inertia, temperature); }

}
