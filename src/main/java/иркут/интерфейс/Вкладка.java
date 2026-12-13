package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class Вкладка extends Контейнер {
    private String title;public Вкладка(String title){super(Компоновка.ВЕРТИКАЛЬНАЯ);this.title=Objects.requireNonNull(title);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String заголовок(){return title;}public void заголовок(String x){title=Objects.requireNonNull(x);}
}
