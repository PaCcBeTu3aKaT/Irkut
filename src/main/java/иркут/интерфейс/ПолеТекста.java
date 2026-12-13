package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import иркут.изображения.*;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public class ПолеТекста extends Элемент {private final Свойство<String> text=Свойство.текстовое("");private String placeholder="";private boolean editable=true;private Consumer<String> change=x->{};private Runnable submit=()->{};
    public ПолеТекста(){} public ПолеТекста(String text){текст(text);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String текст(){return text.значение();}public void текст(String x){text.значение(x);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String приглашение(){return placeholder;}public void приглашение(String x){placeholder=Objects.requireNonNull(x);}
    public boolean редактируемое(){return editable;}public void редактируемое(boolean x){editable=x;}
    public void при_изменении(Consumer<String> x){change=Objects.requireNonNull(x);}public void при_вводе(Runnable x){submit=Objects.requireNonNull(x);}
    public boolean ввести(String x){Objects.requireNonNull(x);if(!активен()||!editable)return false;if(!text.значение().equals(x)){text.значение(x);change.accept(x);}return true;}
    public boolean подтвердить(){if(!активен()||!editable)return false;submit.run();return true;}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Свойство<String> свойство_текста(){return text;}
}
