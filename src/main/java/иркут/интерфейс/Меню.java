package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class Меню extends ПунктМеню {
    private final List<ПунктМеню> items=new ArrayList<>();СтрокаМеню bar;
    public Меню(String text){super(text);}
    public void добавить(ПунктМеню p){Objects.requireNonNull(p);if(p.parent!=null||(p instanceof Меню m&&m.bar!=null))throw new IllegalArgumentException("Пункт уже принадлежит меню");for(ПунктМеню q=this;q!=null;q=q.parent)if(q==p)throw new IllegalArgumentException("Цикл меню");items.add(p);p.parent=this;}
    public boolean удалить(ПунктМеню p){if(!items.remove(p))return false;p.parent=null;return true;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public List<ПунктМеню> пункты(){return List.copyOf(items);}
}
