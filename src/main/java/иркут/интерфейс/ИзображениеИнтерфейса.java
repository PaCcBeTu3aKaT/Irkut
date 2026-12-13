package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import иркут.изображения.*;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class ИзображениеИнтерфейса extends Элемент {private Изображение image;private boolean preserve=true;private long revision;public ИзображениеИнтерфейса(Изображение x){изображение(x);}public void изображение(Изображение x){image=Objects.requireNonNull(x).копия();revision++;}@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Изображение изображение(){return image.копия();}public long версия(){return revision;}public boolean сохранять_пропорции(){return preserve;}public void сохранять_пропорции(boolean x){preserve=x;}}
