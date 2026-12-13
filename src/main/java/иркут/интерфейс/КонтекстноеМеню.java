package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.цвета.*;
import иркут.ввод.Клавиша;
/** Список общих команд элемента, отображаемый по запросу контекстного меню. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class КонтекстноеМеню {
    private final List<КомандаИнтерфейса> commands=new ArrayList<>();
    public КонтекстноеМеню(){}
    public void добавить(КомандаИнтерфейса команда){Objects.requireNonNull(команда);if(commands.contains(команда))throw new IllegalArgumentException("Команда уже в меню");commands.add(команда);}
    public boolean удалить(КомандаИнтерфейса команда){return commands.remove(Objects.requireNonNull(команда));}
    public void очистить(){commands.clear();}
    public int количество(){return commands.size();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public List<КомандаИнтерфейса> команды(){return List.copyOf(commands);}
}
