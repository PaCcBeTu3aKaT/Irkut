package иркут.математика;
import иркут.рантайм.IrkutMetadata;
import иркут.математика.*;
import иркут.наука.внутреннее.*;
import java.util.*;
import java.util.function.*;
public final class СтатистикаВременныхРядов {
    private СтатистикаВременныхРядов() {}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор autocorrelationTime(Вектор data, int maxLag) { if(maxLag<1||maxLag>=data.size())throw new IllegalArgumentException();Вектор ac=Автокорреляция.correlation(data,maxLag);double tau=.5;for(int i=1;i<=maxLag;i+=2){double p=ac.get(i)+(i+1<=maxLag?ac.get(i+1):0);if(p<=0)break;tau+=p;}return new Вектор(new double[]{tau,data.size()/(2*tau)}); }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION, nullability="return=nonnull")
    public static Вектор время_автокорреляции(Вектор data, int maxLag) { return autocorrelationTime(data, maxLag); }
}
