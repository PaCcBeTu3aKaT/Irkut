package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class Геодезические {
    private Геодезические() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор ускорение(Матрица christoffel, Вектор velocity) { int n=velocity.size();if(christoffel.rows()!=n||christoffel.cols()!=Math.multiplyExact(n,n))throw new IllegalArgumentException("Размер символов");double[] a=new double[n];for(int i=0;i<n;i++){for(int j=0;j<n;j++)for(int k=0;k<n;k++)a[i]-=christoffel.get(i,j*n+k)*velocity.get(j)*velocity.get(k);Физика.конечное(a[i]);}return new Вектор(a); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор acceleration(Матрица christoffel, Вектор velocity) { return ускорение(christoffel, velocity); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор траектория(Вектор initial, ВекторноеПоле acceleration, double t0, double t1, double step, double tol, int max) { int n=initial.size()/2;if(n<1||initial.size()%2!=0)throw new IllegalArgumentException("Координаты и скорости");return АдаптивныеОДУ.rk4Vector((t,y)->{double[] v=y.data();Вектор a=acceleration.evaluate(t,y);if(a.size()!=n)throw new IllegalArgumentException("Размер ускорения");double[] r=new double[2*n];for(int i=0;i<n;i++){r[i]=v[n+i];r[n+i]=a.get(i);}return new Вектор(r);},t0,t1,initial,step,tol,tol,max); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор trajectory(Вектор initial, ВекторноеПоле acceleration, double t0, double t1, double step, double tol, int max) { return траектория(initial, acceleration, t0, t1, step, tol, max); }
}
