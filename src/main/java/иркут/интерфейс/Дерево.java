package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class Дерево extends Элемент {
    private УзелДерева root;private final Свойство<String> selection=new Свойство<>("-",x->{if(!x.equals("-"))узел(x);});private Consumer<String> change=x->{};
    public Дерево(УзелДерева root){this.root=Objects.requireNonNull(root);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public УзелДерева корень(){return root;}public void корень(УзелДерева x){root=Objects.requireNonNull(x);selection.значение("-");}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public УзелДерева узел(String path){Objects.requireNonNull(path);var n=root;if(path.isEmpty())return n;for(String s:path.split("/",-1)){if(!s.matches("0|[1-9][0-9]*"))throw new IllegalArgumentException("Путь дерева");n=n.потомки().get(Integer.parseInt(s));}return n;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String путь(){return selection.значение();}public void путь(String x){selection.значение(x);}public void при_изменении(Consumer<String> x){change=Objects.requireNonNull(x);}public boolean выбрать(String x){selection.проверить(x);if(!активен())return false;if(!путь().equals(x)){путь(x);change.accept(x);}return true;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Свойство<String> свойство_пути(){return selection;}
}
