package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class ПанельВкладок extends Контейнер {
    private final Свойство<Integer> selection=new Свойство<>(-1,x->{if(x< -1||x>=количество())throw new IndexOutOfBoundsException(x);});private Consumer<Integer> change=x->{};
    public ПанельВкладок(){super(Компоновка.ВЕРТИКАЛЬНАЯ);}
    @Override public void добавить(Элемент e){if(!(e instanceof Вкладка))throw new IllegalArgumentException("Требуется вкладка");super.добавить(e);if(количество()==1)selection.значение(0);}
    @Override public boolean удалить(Элемент e){int index=элементы().indexOf(e),old=индекс();if(!super.удалить(e))return false;if(index<old)selection.значение(old-1);else if(index==old)selection.значение(Math.min(old,количество()-1));return true;}
    @Override public void очистить(){super.очистить();selection.значение(-1);}
    public int индекс(){return selection.значение();}public void индекс(int x){selection.значение(x);}
    public void при_изменении(Consumer<Integer> x){change=Objects.requireNonNull(x);}public boolean выбрать(int x){selection.проверить(x);if(!активен()||(x>=0&&!элемент(x).активен()))return false;if(x!=индекс()){индекс(x);change.accept(x);}return true;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Свойство<Integer> свойство_индекса(){return selection;}
    @Override public void переместить(int откуда,int куда){Элемент chosen=индекс()<0?null:элемент(индекс());super.переместить(откуда,куда);if(chosen!=null)индекс(элементы().indexOf(chosen));}
}
