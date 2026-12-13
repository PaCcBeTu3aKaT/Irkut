package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class МетодСтепеней {
    private МетодСтепеней() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор dominant(Матрица a, Вектор initial, double tol, int limit) { int n=a.rows();if(n!=a.cols()||n!=initial.size()||!(tol>0)||limit<1)throw new IllegalArgumentException();double[] x=initial.data();double norm=0;for(double z:x)norm=Math.hypot(norm,z);if(!(norm>0&&Double.isFinite(norm)))throw new IllegalArgumentException();for(int i=0;i<n;i++)x[i]/=norm;for(int k=0;k<limit;k++){double[] y=new double[n];for(int i=0;i<n;i++)for(int j=0;j<n;j++)y[i]+=a.get(i,j)*x[j];double lambda=0,err=0;norm=0;for(int i=0;i<n;i++){lambda+=x[i]*y[i];norm=Math.hypot(norm,y[i]);}for(int i=0;i<n;i++)err=Math.hypot(err,y[i]-lambda*x[i]);if(err<=tol){double[] out=new double[n+1];out[0]=lambda;System.arraycopy(x,0,out,1,n);return new Вектор(out);}if(!(norm>0&&Double.isFinite(norm)))throw new ArithmeticException();for(int i=0;i<n;i++)x[i]=y[i]/norm;}throw new ArithmeticException("Нет сходимости"); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор доминирующее(Матрица a, Вектор initial, double tol, int limit) { return dominant(a, initial, tol, limit); }
}
