package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import иркут.изображения.*;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public class Контейнер extends Элемент {
    private final ArrayList<Элемент> children=new ArrayList<>();private final Компоновка layout;private int columns;
    public Контейнер(Компоновка layout){this(layout,1);}public Контейнер(Компоновка layout,int columns){this.layout=Objects.requireNonNull(layout);if(columns<1)throw new IllegalArgumentException("Столбцы");this.columns=columns;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Компоновка компоновка(){return layout;} public int столбцы(){return columns;}public void столбцы(int x){if(x<1)throw new IllegalArgumentException("Столбцы");columns=x;}
    public void добавить(Элемент e){Objects.requireNonNull(e);if(e.parent()!=null)throw new IllegalArgumentException("Элемент уже в контейнере");for(Элемент p=this;p!=null;p=p.parent())if(p==e)throw new IllegalArgumentException("Цикл интерфейса");children.add(e);e.parent(this);}
    public boolean удалить(Элемент e){if(!children.remove(e))return false;e.parent(null);return true;}
    public void очистить(){for(var e:children)e.parent(null);children.clear();}
    public int количество(){return children.size();} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Элемент элемент(int i){return children.get(i);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public List<Элемент> элементы(){return List.copyOf(children);}
    public void переместить(int откуда,int куда){Objects.checkIndex(откуда,children.size());Objects.checkIndex(куда,children.size());if(откуда!=куда){Элемент e=children.remove(откуда);children.add(куда,e);}}
}
