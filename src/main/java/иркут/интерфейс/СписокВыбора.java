package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import иркут.изображения.*;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class СписокВыбора extends Элемент {private final Свойство<List<String>> options=Свойство.списочное(List.of());private final Свойство<Integer> selected=new Свойство<>(-1,x->{if(x< -1||x>=options.значение().size())throw new IndexOutOfBoundsException(x);});private Consumer<Integer> change=x->{};
    public СписокВыбора(){options.наблюдать(x->{if(индекс()>=x.size())индекс(-1);});}public СписокВыбора(List<String> x){this();варианты(x); }public void варианты(List<String> x){options.значение(x);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public List<String> варианты(){return options.значение();}public int индекс(){return selected.значение();}public void индекс(int x){if(x< -1||x>=options.значение().size())throw new IndexOutOfBoundsException(x);selected.значение(x);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String выбранное(){return selected.значение()<0?"":options.значение().get(selected.значение());}public void при_изменении(Consumer<Integer> x){change=Objects.requireNonNull(x);}
    public boolean выбрать(int x){if(x< -1||x>=options.значение().size())throw new IndexOutOfBoundsException(x);if(!активен())return false;if(selected.значение()!=x){selected.значение(x);change.accept(x);}return true;}
    public void добавить_вариант(String x){var a=new ArrayList<>(options.значение());a.add(Objects.requireNonNull(x));options.значение(a);}
    public void очистить_варианты(){options.значение(List.of());selected.значение(-1);}

    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Свойство<Integer> свойство_индекса(){return selected;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Свойство<List<String>> свойство_вариантов(){return options;}
    public void варианты(иркут.коллекции.Список<String> values){var a=new ArrayList<String>();for(String x:values)a.add(x);варианты(a);}
}
