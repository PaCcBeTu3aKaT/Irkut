package иркут.математика;

import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;

public final class ГауссовскийНаивныйБайес {
    private ГауссовскийНаивныйБайес() {}
    private static void require(boolean value) { if(!value) throw new IllegalArgumentException("Параметры"); }
    private static void finite(double... values) { for(double x:values) require(Double.isFinite(x)); }

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор вероятности(Вектор x, Матрица means, Матрица variances, Вектор priors) {
        int n=means.rows(),d=means.cols();require(x.size()==d&&variances.rows()==n&&variances.cols()==d&&priors.size()==n);finite(x.data());finite(means.data());finite(variances.data());finite(priors.data());double[] logs=new double[n];double max=Double.NEGATIVE_INFINITY;for(int i=0;i<n;i++){double p=priors.get(i);require(p>=0);double z=Math.log(p);for(int j=0;j<d;j++){double v=variances.get(i,j);require(v>0);double q=(x.get(j)-means.get(i,j))/Math.sqrt(v);z-=.5*(Math.log(2*Math.PI)+Math.log(v)+q*q);}logs[i]=z;max=Math.max(max,z);}if(!Double.isFinite(max))throw new ArithmeticException("Вырожденная вероятность");double sum=0;for(int i=0;i<n;i++){logs[i]=Math.exp(logs[i]-max);sum+=logs[i];}for(int i=0;i<n;i++)logs[i]/=sum;return new Вектор(logs);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор posterior(Вектор x, Матрица means, Матрица variances, Вектор priors) { return вероятности(x, means, variances, priors); }

}
