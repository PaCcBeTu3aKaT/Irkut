package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class МногочастичнаяКвантоваяДинамика {
    private МногочастичнаяКвантоваяДинамика() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица эволюция(Матрица initial, Вектор potential, Вектор sizes, Вектор spacing, Вектор masses, double dt, int steps) { int d=sizes.size(),n=1;if(spacing.size()!=d||masses.size()!=d||initial.cols()!=2||steps<0)throw new IllegalArgumentException("Размер");int[] shape=new int[d],stride=new int[d];for(int a=0;a<d;a++){double s=sizes.get(a);if(!(s>=1&&s<=Integer.MAX_VALUE&&s==Math.rint(s)))throw new IllegalArgumentException("Сетка");stride[a]=n;shape[a]=(int)s;n=Math.multiplyExact(n,shape[a]);Физика.положительное(spacing.get(a));Физика.положительное(masses.get(a));}if(initial.rows()!=n||potential.size()!=n)throw new IllegalArgumentException("Конфигурационное пространство");Физика.конечное(dt);double[] re=new double[n],im=new double[n],v=potential.data();for(int i=0;i<n;i++){re[i]=Физика.конечное(initial.get(i,0));im[i]=Физика.конечное(initial.get(i,1));Физика.конечное(v[i]);}for(int k=0;k<steps;k++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();КвантоваяДинамика3D.phase(re,im,v,dt/2);for(int a=0;a<d;a++)КвантоваяДинамика3D.axis(re,im,shape,stride,a,masses.get(a),spacing.get(a),dt);КвантоваяДинамика3D.phase(re,im,v,dt/2);}double[] out=new double[Math.multiplyExact(n,2)];for(int i=0;i<n;i++){out[i*2]=Физика.конечное(re[i]);out[i*2+1]=Физика.конечное(im[i]);}return new Матрица(n,2,out); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица evolve(Матрица initial, Вектор potential, Вектор sizes, Вектор spacing, Вектор masses, double dt, int steps) { return эволюция(initial, potential, sizes, spacing, masses, dt, steps); }
    public static double норма(Матрица state, Вектор spacing) { if(state.cols()!=2)throw new IllegalArgumentException("Размер");BigDecimal cell=BigDecimal.ONE;for(double h:spacing.data())cell=cell.multiply(new BigDecimal(Физика.положительное(h)));BigDecimal sum=BigDecimal.ZERO;for(double x:state.data()){BigDecimal y=new BigDecimal(Физика.конечное(x));sum=sum.add(y.multiply(y));}return Физика.конечное(sum.multiply(cell).doubleValue()); }
    public static double norm(Матрица state, Вектор spacing) { return норма(state, spacing); }
}
