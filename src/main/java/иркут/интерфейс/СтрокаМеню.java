package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class СтрокаМеню extends Элемент {
    private final List<Меню> menus=new ArrayList<>();public СтрокаМеню(){}
    public void добавить(Меню m){Objects.requireNonNull(m);if(m.bar!=null||m.parent!=null)throw new IllegalArgumentException("Меню уже принадлежит другому элементу");menus.add(m);m.bar=this;}
    public boolean удалить(Меню m){if(!menus.remove(m))return false;m.bar=null;return true;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public List<Меню> меню(){return List.copyOf(menus);}
    public void очистить(){for(var m:List.copyOf(menus))удалить(m);}
}
