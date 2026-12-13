package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ПреобразованиеФурье3D {
    private ПреобразованиеФурье3D() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор преобразовать(Вектор input, int nx, int ny, int nz, boolean inverse) {
        require(nx>0&&ny>0&&nz>0);int n=Math.multiplyExact(Math.multiplyExact(nx,ny),nz);require(input.size()==Math.multiplyExact(n,2));double[] a=input.data();finite(a);int stride=1;for(int len:new int[]{nx,ny,nz}){int span=Math.multiplyExact(stride,len);double[] line=new double[2*len];for(int base=0;base<n;base+=span)for(int off=0;off<stride;off++){for(int k=0;k<len;k++){int i=2*(base+off+k*stride);line[2*k]=a[i];line[2*k+1]=a[i+1];}double[] q=ПреобразованиеБлюстейна.fft(new Матрица(len,2,line),inverse).data();for(int k=0;k<len;k++){int i=2*(base+off+k*stride);a[i]=q[2*k];a[i+1]=q[2*k+1];}}stride=span;}return new Вектор(a);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор fft(Вектор input, int nx, int ny, int nz, boolean inverse) { return преобразовать(input, nx, ny, nz, inverse); }

}
