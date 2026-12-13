package иркут.физика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.BigInteger;

public final class РелятивистскаяМеханика {
    private РелятивистскаяМеханика() {}
    private static double[] vector(Вектор a,int n){double[] v=a.data();if(v.length!=n)throw new IllegalArgumentException("Размер вектора");for(double q:v)Физика.конечное(q);return v;}

    public static double интервал(Вектор four) {
        double[] v=vector(four,4);double result=v[0]*v[0]-v[1]*v[1]-v[2]*v[2]-v[3]*v[3],scale=0;for(double x:v)scale=Math.max(scale,Math.abs(x));if(Double.isFinite(result)&&Math.abs(result)>scale*scale*1e-8)return result;
        java.math.BigDecimal exact=java.math.BigDecimal.ZERO;for(int i=0;i<4;i++){var x=new java.math.BigDecimal(v[i]);var sq=x.multiply(x);exact=i==0?exact.add(sq):exact.subtract(sq);}return Физика.конечное(exact.doubleValue());
    }
    public static double intervalSquared(Вектор four) { return интервал(four); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор преобразование_лоренца(Вектор four, Вектор velocity) {
        double[] v=vector(four,4),b=vector(velocity,3);double b2=0,dot=0;for(int i=0;i<3;i++){b[i]/=Физика.c;b2+=b[i]*b[i];dot+=b[i]*v[i+1];}if(!(b2<1))throw new IllegalArgumentException("Скорость света");double g=1/Math.sqrt(1-b2),factor=g*g/(g+1)*dot-g*v[0];v[0]=g*(v[0]-dot);for(int i=0;i<3;i++)v[i+1]+=factor*b[i];for(double x:v)Физика.конечное(x);return new Вектор(v);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор boost(Вектор four, Вектор velocity) { return преобразование_лоренца(four, velocity); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор четырёхимпульс(double mass, Вектор velocity) {
        Физика.положительное(mass);double[] v=vector(velocity,3);double speed=Math.hypot(Math.hypot(v[0],v[1]),v[2]),g=Относительность.lorentz(speed);return new Вектор(new double[]{Физика.конечное(g*mass*Физика.c),Физика.конечное(g*mass*v[0]),Физика.конечное(g*mass*v[1]),Физика.конечное(g*mass*v[2])});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор fourMomentum(double mass, Вектор velocity) { return четырёхимпульс(mass, velocity); }
}
