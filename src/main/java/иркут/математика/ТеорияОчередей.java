package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import java.util.*;
import java.math.*;
import java.util.function.*;
public final class ТеорияОчередей {
    private ТеорияОчередей() {}
    private static double logadd(double a,double b){return Math.max(a,b)+Math.log1p(Math.exp(-Math.abs(a-b)));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор марковская_очередь(double arrival, double service, int servers) {
        if(!(arrival>=0&&Double.isFinite(arrival)&&service>0&&Double.isFinite(service))||servers<1)throw new IllegalArgumentException();double a=arrival/service,rho=a/servers;if(!(rho<1))throw new IllegalArgumentException("Неустойчивая очередь");if(a==0)return new Вектор(new double[]{1,0,0,1/service});double logterm=0,logsum=0;for(int k=1;k<servers;k++){logterm+=Math.log(a)-Math.log(k);logsum=logadd(logsum,logterm);}logterm+=Math.log(a)-Math.log(servers)-Math.log1p(-rho);double z=logadd(logsum,logterm),wait=Math.exp(logterm-z),wq=wait/(servers*service-arrival);return new Вектор(new double[]{Math.exp(-z),wait,arrival*wq,wq+1/service});
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор mmc(double arrival, double service, int servers) { return марковская_очередь(arrival, service, servers); }
}
