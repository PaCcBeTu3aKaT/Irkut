package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import иркут.изображения.*;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class Кнопка extends Элемент {private final Свойство<String> text=Свойство.текстовое("");private Runnable action=()->{};public Кнопка(String x){text.значение(x);} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String текст(){return text.значение();}public void текст(String x){text.значение(x);}public void при_нажатии(Runnable callback){action=Objects.requireNonNull(callback);}public boolean нажать(){if(!активен())return false;action.run();return true;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Свойство<String> свойство_текста(){return text;}
}
