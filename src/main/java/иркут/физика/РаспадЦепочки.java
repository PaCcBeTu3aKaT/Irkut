package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class РаспадЦепочки {
    private РаспадЦепочки() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор эволюция(Вектор initial, Вектор rates, double time) {
        int n=initial.size();if(rates.size()!=n||!(time>=0&&Double.isFinite(time)))throw new IllegalArgumentException();double[] a=new double[Math.multiplyExact(n,n)];for(int i=0;i<n;i++){double k=rates.get(i);if(!(k>=0&&Double.isFinite(k)&&initial.get(i)>=0&&Double.isFinite(initial.get(i))))throw new IllegalArgumentException();a[i*n+i]=-k*time;if(i+1<n)a[(i+1)*n+i]=k*time;}Матрица e=МатричныеФункции.expm(new Матрица(n,n,a));double[] out=new double[n];for(int i=0;i<n;i++)for(int j=0;j<n;j++)out[i]+=e.get(i,j)*initial.get(j);return new Вектор(out);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор evolve(Вектор initial, Вектор rates, double time) { return эволюция(initial, rates, time); }
}
