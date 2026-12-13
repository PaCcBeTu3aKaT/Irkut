package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import иркут.изображения.*;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class Надпись extends Элемент {private final Свойство<String> text=Свойство.текстовое("");private boolean wrap;public Надпись(String x){text.значение(x);} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String текст(){return text.значение();}public void текст(String x){text.значение(x);}public boolean перенос_строк(){return wrap;}public void перенос_строк(boolean x){wrap=x;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Свойство<String> свойство_текста(){return text;}
}
