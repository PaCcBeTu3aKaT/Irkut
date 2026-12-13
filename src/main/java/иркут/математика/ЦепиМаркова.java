package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ЦепиМаркова {
    private ЦепиМаркова() {}

    private static double[] check(Матрица p){int n=p.rows();if(n!=p.cols())throw new IllegalArgumentException("Размер");double[] a=p.raw();for(int i=0;i<n;i++){double s=0;int row=i*n;for(int j=0;j<n;j++){double x=a[row+j];if(!(x>=0&&x<=1))throw new IllegalArgumentException("Вероятность");s+=x;}if(Math.abs(s-1)>1e-12)throw new IllegalArgumentException("Сумма строки");}return a;}
    private static void step(double[] a,double[] x,double[] y,int n){Arrays.fill(y,0);for(int i=0;i<n;i++){double xi=x[i];int row=i*n;for(int j=0;j<n;j++)y[j]+=xi*a[row+j];}}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор распределение(Матрица p, Вектор initial, int steps) { var a=check(p);int n=p.rows();if(initial.size()!=n||steps<0)throw new IllegalArgumentException("Размер");double[] x=initial.data(),y=new double[n];double sum=0;for(double v:x){if(!(v>=0&&v<=1))throw new IllegalArgumentException("Вероятность");sum+=v;}if(Math.abs(sum-1)>1e-12)throw new IllegalArgumentException("Сумма");for(int i=0;i<steps;i++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();step(a,x,y,n);double[] tmp=x;x=y;y=tmp;}return new Вектор(x,true); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор distribution(Матрица p, Вектор initial, int steps) { return распределение(p, initial, steps); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор стационарное(Матрица p, double tol, int max) { var a=check(p);int n=p.rows();if(!(tol>0&&tol<1)||max<1)throw new IllegalArgumentException("Параметры");double[] x=new double[n],y=new double[n];Arrays.fill(x,1.0/n);for(int k=0;k<max;k++){if(Thread.currentThread().isInterrupted())throw new java.util.concurrent.CancellationException();step(a,x,y,n);double err=0;for(int j=0;j<n;j++)err+=Math.abs(x[j]-y[j]);if(err<=tol)return new Вектор(x,true);for(int j=0;j<n;j++)x[j]=.5*x[j]+.5*y[j];}throw new ArithmeticException("Нет сходимости"); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор stationary(Матрица p, double tol, int max) { return стационарное(p, tol, max); }
}
