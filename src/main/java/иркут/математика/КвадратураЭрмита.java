package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class КвадратураЭрмита {
    private КвадратураЭрмита() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица узлы(int n) {
        require(n>=1);double[] j=new double[Math.multiplyExact(n,n)];for(int i=0;i<n;i++){j[i*n+i]=0;if(i+1<n)j[i*n+i+1]=j[(i+1)*n+i]=Math.sqrt((i+1)/2.0);}Матрица e=СимметричныйСпектр.diagonalize(new Матрица(n,n,j),1e-13,100);Integer[] ix=new Integer[n];for(int i=0;i<n;i++)ix[i]=i;Arrays.sort(ix,Comparator.comparingDouble(i->e.get(0,i)));double[] a=new double[2*n];for(int i=0;i<n;i++){a[2*i]=e.get(0,ix[i]);double u=e.get(1,ix[i]);a[2*i+1]=(Math.sqrt(Math.PI))*u*u;}return new Матрица(n,2,a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица nodes(int n) { return узлы(n); }

    public static double интеграл(DoubleUnaryOperator f, int n) {
        Матрица a=узлы(n);double s=0;for(int i=0;i<n;i++)s+=a.get(i,1)*f.applyAsDouble(a.get(i,0));if(!Double.isFinite(s))throw new ArithmeticException();return s;
    }
    public static double integrate(DoubleUnaryOperator f, int n) { return интеграл(f, n); }

}
