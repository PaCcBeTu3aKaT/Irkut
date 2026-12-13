package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.math.*;
import java.util.*;
import java.util.function.*;
public final class МатричныеФункции {
    private МатричныеФункции() {}
    private static double maxNorm(Матрица a){double norm=0;for(int i=0;i<a.rows();i++){double sum=0;for(int j=0;j<a.cols();j++)sum+=Math.abs(a.get(i,j));norm=Math.max(norm,sum);}if(!Double.isFinite(norm))throw new ArithmeticException("Норма матрицы");return norm;}
    private static Матрица eye(int n){double[] a=new double[Math.multiplyExact(n,n)];for(int i=0;i<n;i++)a[i*n+i]=1;return new Матрица(n,n,a);}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица экспонента(Матрица a) {
        if(a.rows()!=a.cols())throw new IllegalArgumentException();double norm=maxNorm(a);int s=norm<=.5?0:Math.max(0,Math.getExponent(norm)+2);Матрица b=a.mul(Math.scalb(1.0,-s)),sum=eye(a.rows()),term=sum;for(int k=1;k<=64;k++){term=term.mul(b).mul(1.0/k);sum=sum.add(term);if(maxNorm(term)<=Math.ulp(1.0)*maxNorm(sum))break;if(k==64)throw new ArithmeticException("Экспонента");}for(int k=0;k<s;k++){sum=sum.mul(sum);maxNorm(sum);}return sum;
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица expm(Матрица a) { return экспонента(a); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица степень(Матрица a, long n) {
        if(a.rows()!=a.cols()||n<0)throw new IllegalArgumentException();Матрица r=eye(a.rows());while(n!=0){if((n&1)!=0)r=r.mul(a);n>>>=1;if(n!=0)a=a.mul(a);}maxNorm(r);return r;
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица pow(Матрица a, long n) { return степень(a, n); }
}
