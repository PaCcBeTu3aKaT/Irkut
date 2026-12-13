package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import иркут.изображения.*;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class ПолосаПрогресса extends Элемент {private final Свойство<Double> progress=new Свойство<>(0.0,x->{if(!(x==-1||x>=0&&x<=1))throw new IllegalArgumentException("Прогресс −1 или 0–1");});public ПолосаПрогресса(){this(0);}public ПолосаПрогресса(double x){значение(x);}public double значение(){return progress.значение();}public void значение(double x){if(!(x==-1||x>=0&&x<=1))throw new IllegalArgumentException("Прогресс −1 или 0–1");progress.значение(x);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Свойство<Double> свойство_значения(){return progress;}
}
