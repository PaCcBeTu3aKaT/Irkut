package иркут.анимация.скелетная;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.анимация.скелетная")
public final class ОграничениеСустава {
    private final String кость;
    private final double минимум,максимум;
    public ОграничениеСустава(String кость,double минимум,double максимум){if(Objects.requireNonNull(кость).isBlank()||!Double.isFinite(минимум)||!Double.isFinite(максимум)||минимум>максимум||минимум < -360||максимум>360)throw new IllegalArgumentException("Некорректное ограничение угла");this.кость=кость;this.минимум=минимум;this.максимум=максимум;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String кость(){return кость;}
    public double минимум(){return минимум;}
    public double максимум(){return максимум;}
    public double ограничить(double угол){if(!Double.isFinite(угол))throw new IllegalArgumentException("Неконечный угол");return Math.max(минимум,Math.min(максимум,угол));}
}
