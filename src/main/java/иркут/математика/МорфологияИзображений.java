package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class МорфологияИзображений {
    private МорфологияИзображений() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица фильтр(Матрица a, int radius, boolean dilation) {
        require(radius>=0);finite(a.data());int r=a.rows(),c=a.cols();double[] out=new double[Math.multiplyExact(r,c)];for(int i=0;i<r;i++)for(int j=0;j<c;j++){double v=a.get(i,j);for(int y=(int)Math.max(0L,(long)i-radius);y<=Math.min(r-1L,(long)i+radius);y++)for(int x=(int)Math.max(0L,(long)j-radius);x<=Math.min(c-1L,(long)j+radius);x++)v=dilation?Math.max(v,a.get(y,x)):Math.min(v,a.get(y,x));out[i*c+j]=v;}return new Матрица(r,c,out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица filter(Матрица a, int radius, boolean dilation) { return фильтр(a, radius, dilation); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица открытие(Матрица a, int radius) {
        return filter(filter(a,radius,false),radius,true);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица opening(Матрица a, int radius) { return открытие(a, radius); }

}
