package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ЛогарифмическийОпределитель {
    private ЛогарифмическийОпределитель() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор знак_логарифм(Матрица input) {
        int n=input.rows();require(input.cols()==n);double[] original=input.raw();finite(original);try{return eliminate(original.clone(),n,0);}catch(ArithmeticException initial){double[] a=original.clone();long expSum=0;boolean changed=false;for(int i=0;i<n;i++){double max=0;for(int j=0;j<n;j++)max=Math.max(max,Math.abs(a[i*n+j]));if(max==0)return new Вектор(new double[]{0,Double.NEGATIVE_INFINITY});int exp=Math.getExponent(max);if(exp==0)continue;changed=true;expSum+=exp;for(int j=0;j<n;j++){int k=i*n+j;double q=Math.scalb(a[k],-exp);if(!Double.isFinite(q)||Math.scalb(q,exp)!=a[k])throw initial;a[k]=q;}}if(!changed)throw initial;return eliminate(a,n,expSum*Math.log(2));}
    }
    private static Вектор eliminate(double[] a,int n,double shift){double sign=1,log=0,comp=0;for(int k=0;k<n;k++){иркут.наука.внутреннее.Ядро.cancel();int p=k;for(int i=k+1;i<n;i++)if(Math.abs(a[i*n+k])>Math.abs(a[p*n+k]))p=i;if(a[p*n+k]==0)return new Вектор(new double[]{0,Double.NEGATIVE_INFINITY});if(p!=k){sign=-sign;for(int j=k;j<n;j++){double q=a[k*n+j];a[k*n+j]=a[p*n+j];a[p*n+j]=q;}}double q=a[k*n+k];sign*=Math.copySign(1,q);double y=Math.log(Math.abs(q))-comp,t=log+y;comp=(t-log)-y;log=t;for(int i=k+1;i<n;i++){double f=a[i*n+k]/q;for(int j=k+1;j<n;j++)a[i*n+j]=result(a[i*n+j]-f*a[k*n+j]);}}return new Вектор(new double[]{sign,result(log+shift)});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор slogdet(Матрица input) { return знак_логарифм(input); }

}
