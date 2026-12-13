package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import иркут.изображения.*;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class Флажок extends Элемент {private final Свойство<String> text=Свойство.текстовое("");private final Свойство<Boolean> checked=Свойство.логическое(false);private Consumer<Boolean> change=x->{};public Флажок(String text){this(text,false);}public Флажок(String text,boolean checked){this.text.значение(text);this.checked.значение(checked);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String текст(){return text.значение();}public void текст(String x){text.значение(x);}public boolean отмечен(){return checked.значение();}public void отмечен(boolean x){checked.значение(x);}public void при_изменении(Consumer<Boolean> x){change=Objects.requireNonNull(x);}
    public boolean выбрать(boolean x){if(!активен())return false;if(checked.значение()!=x){checked.значение(x);change.accept(x);}return true;} public boolean переключить(){return выбрать(!checked.значение());}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Свойство<String> свойство_текста(){return text;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Свойство<Boolean> свойство_отметки(){return checked;}
}
