package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ПреобразованиеФурье2D {
    private ПреобразованиеФурье2D() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица преобразовать(Матрица input, boolean inverse) {
        int r=input.rows(),c=input.cols()/2;require(c>0&&input.cols()%2==0);double[] out=input.data();finite(out);double[] line=new double[2*c];for(int i=0;i<r;i++){System.arraycopy(out,i*2*c,line,0,line.length);double[] t=ПреобразованиеБлюстейна.fft(new Матрица(c,2,line),inverse).data();System.arraycopy(t,0,out,i*2*c,t.length);}line=new double[2*r];for(int j=0;j<c;j++){for(int i=0;i<r;i++){line[2*i]=out[2*(i*c+j)];line[2*i+1]=out[2*(i*c+j)+1];}double[] t=ПреобразованиеБлюстейна.fft(new Матрица(r,2,line),inverse).data();for(int i=0;i<r;i++){out[2*(i*c+j)]=t[2*i];out[2*(i*c+j)+1]=t[2*i+1];}}return new Матрица(r,2*c,out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица fft(Матрица input, boolean inverse) { return преобразовать(input, inverse); }

}
