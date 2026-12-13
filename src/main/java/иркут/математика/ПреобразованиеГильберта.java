package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ПреобразованиеГильберта {
    private ПреобразованиеГильберта() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор преобразовать(Вектор signal) { Матрица a=analytic(signal);double[] z=new double[a.rows()];for(int i=0;i<z.length;i++)z[i]=a.get(i,1);return new Вектор(z); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор transform(Вектор signal) { return преобразовать(signal); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица аналитический_сигнал(Вектор signal) { int n=signal.size();double[] v=new double[Math.multiplyExact(2,n)];for(int i=0;i<n;i++)v[2*i]=signal.get(i);v=БыстроеФурье.fft(new Матрица(n,2,v),false).data();for(int k=1;k<n;k++){double factor=k<(n+1)/2?2:k==n/2&&n%2==0?1:0;v[2*k]*=factor;v[2*k+1]*=factor;}return БыстроеФурье.fft(new Матрица(n,2,v),true); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Матрица analytic(Вектор signal) { return аналитический_сигнал(signal); }
}
