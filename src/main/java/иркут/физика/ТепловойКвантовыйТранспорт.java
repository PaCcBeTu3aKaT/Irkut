package иркут.физика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.util.function.*;
import java.math.*;
public final class ТепловойКвантовыйТранспорт {
    private ТепловойКвантовыйТранспорт() {}
    private static void require(boolean ok){if(!ok)throw new IllegalArgumentException("Параметры");}
    private static void finite(double... a){for(double x:a)require(Double.isFinite(x));}
    private static double result(double x){if(!Double.isFinite(x))throw new ArithmeticException("Неконечный результат");return x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор моменты(Вектор energy, Вектор transmission, double mu, double thermalEnergy) {
        int n=energy.size();require(n>=2&&transmission.size()==n&&thermalEnergy>0);finite(mu,thermalEnergy);double[] e=energy.data(),t=transmission.data(),s=new double[3],prev=new double[3];finite(e);finite(t);for(int i=0;i<n;i++){require(t[i]>=0&&(i==0||e[i]>e[i-1]));double z=(e[i]-mu)/thermalEnergy;double f=Math.exp(-Math.abs(z));double w=t[i]*(f/(1+f)/(1+f))/thermalEnergy;double d=e[i]-mu;for(int k=0;k<3;k++){double v=result(w);if(i>0)s[k]+= (e[i]-e[i-1])*.5*(v+prev[k]);prev[k]=v;w*=d;}}finite(s);return new Вектор(s);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор moments(Вектор energy, Вектор transmission, double mu, double thermalEnergy) { return моменты(energy, transmission, mu, thermalEnergy); }

}
