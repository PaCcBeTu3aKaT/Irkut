package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class КосмологическиеРасстояния {
    private КосмологическиеРасстояния() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор расстояния(double redshift, double hubble, double matter, int intervals) {
        finite(redshift,hubble,matter);require(redshift>=0&&hubble>0&&matter>=0&&matter<=1&&intervals>=2&&intervals%2==0);double h=redshift/intervals,s=0;for(int i=0;i<=intervals;i++){double z=1+i*h;double e=Math.sqrt(matter*z*z*z+1-matter);s+=(i==0||i==intervals?1:i%2==0?2:4)/e;}double d=result(299792.458/hubble*(h/3)*s);return new Вектор(new double[]{d,d/(1+redshift),result(d*(1+redshift))});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор distances(double redshift, double hubble, double matter, int intervals) { return расстояния(redshift, hubble, matter, intervals); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор общие_расстояния(double z, double hubble, double radiation, double matter, double curvature, double lambda, int intervals) {
        finite(z,hubble,radiation,matter,curvature,lambda);
        require(z>=0&&hubble>0&&radiation>=0&&matter>=0&&Math.abs(radiation+matter+curvature+lambda-1)<=1e-10&&intervals>=2&&intervals%2==0);
        double dh=299792.458/hubble;
        double dc=Космология.comovingDistance(z,hubble*1000,radiation,matter,curvature,lambda,intervals);
        double q=Math.sqrt(Math.abs(curvature)),u=q*dc/dh,dm;
        if(q==0||Math.abs(u)<1e-8)dm=dc;else dm=dh*(curvature>0?Math.sinh(u):Math.sin(u))/q;
        if(curvature<0&&u>=Math.PI)throw new ArithmeticException("За пределами первой антиподальной области замкнутой модели");
        double e=Космология.hubble(z,1,radiation,matter,curvature,lambda);
        return new Вектор(new double[]{result(dc),result(dm),result(dm/(1+z)),result(dm*(1+z)),result(dh/e*dm*dm)});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор generalDistances(double z, double hubble, double radiation, double matter, double curvature, double lambda, int intervals) { return общие_расстояния(z,hubble,radiation,matter,curvature,lambda,intervals); }
}
