package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class УравнениеРейнольдса {
    private УравнениеРейнольдса() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор давление(Вектор thickness, double dx, double viscosity, double speed, double left, double right) { Ядро.finite(dx,viscosity,speed,left,right);int n=thickness.size();Ядро.require(n>=2&&dx>0&&viscosity>0);double[] h=thickness.data(),l=new double[n],d=new double[n],u=new double[n],r=new double[n];for(double x:h)Ядро.require(x>0&&Double.isFinite(x));d[0]=d[n-1]=1;r[0]=left;r[n-1]=right;for(int i=1;i<n-1;i++){double hm=(h[i]+h[i-1])/2,hp=(h[i]+h[i+1])/2;l[i]=-hm*hm*hm;u[i]=-hp*hp*hp;d[i]=-l[i]-u[i];r[i]=-3*viscosity*speed*dx*(h[i+1]-h[i-1]);}return ТрёхдиагональныеСистемы.solve(new Вектор(l),new Вектор(d),new Вектор(u),new Вектор(r)); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор pressure(Вектор thickness, double dx, double viscosity, double speed, double left, double right) { return давление(thickness, dx, viscosity, speed, left, right); }
}
