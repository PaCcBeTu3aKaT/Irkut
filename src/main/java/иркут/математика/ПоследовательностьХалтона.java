package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ПоследовательностьХалтона {
    private ПоследовательностьХалтона() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица точки(int count, int dimension, int skip) {
        require(count>0&&dimension>0&&dimension<=256&&skip>=0);int[] p=new int[dimension];for(int i=0,k=2;i<dimension;k++){boolean ok=true;for(int j=2;j<=k/j;j++)if(k%j==0){ok=false;break;}if(ok)p[i++]=k;}double[] out=new double[Math.multiplyExact(count,dimension)];for(int i=0;i<count;i++)for(int j=0;j<dimension;j++){long k=(long)skip+i+1;double s=0,w=1.0/p[j];while(k>0){s+=(k%p[j])*w;k/=p[j];w/=p[j];}out[i*dimension+j]=s;}return new Матрица(count,dimension,out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица points(int count, int dimension, int skip) { return точки(count, dimension, skip); }

}
