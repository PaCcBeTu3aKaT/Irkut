package иркут.анимация;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.цвета.Цвет;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.анимация")
public final class ПереходАнимации {
    private final String от,к,условие;
    private final boolean значение;
    private final double ожидание,смешивание;
    public ПереходАнимации(String от,String к,String условие,boolean значение,double ожидание,double смешивание){
        if(Objects.requireNonNull(от).isBlank()||Objects.requireNonNull(к).isBlank()||от.equals(к)||Objects.requireNonNull(условие).isBlank())throw new IllegalArgumentException("Имена и различные состояния перехода");
        this.от=от;this.к=к;this.условие=условие;this.значение=значение;this.ожидание=Плавность.time(ожидание);this.смешивание=Плавность.time(смешивание);
    }
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String от(){return от;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String к(){return к;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String условие(){return условие;}
    public boolean значение(){return значение;}
    public double ожидание(){return ожидание;}
    public double смешивание(){return смешивание;}
}
