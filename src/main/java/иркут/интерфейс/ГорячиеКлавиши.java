package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.цвета.*;
import иркут.ввод.Клавиша;
/** Реестр сочетаний одного окна; дубликаты отклоняются, обработчики не сериализуются. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class ГорячиеКлавиши {
    private final Map<ГорячаяКлавиша,КомандаИнтерфейса> commands=new LinkedHashMap<>();
    public ГорячиеКлавиши(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Подписка привязать(ГорячаяКлавиша сочетание,КомандаИнтерфейса команда){Objects.requireNonNull(сочетание);Objects.requireNonNull(команда);if(commands.putIfAbsent(сочетание,команда)!=null)throw new IllegalArgumentException("Сочетание уже занято");return new Подписка(()->commands.remove(сочетание,команда));}
    public boolean выполнить(ГорячаяКлавиша сочетание){var c=commands.get(Objects.requireNonNull(сочетание));return c!=null&&c.выполнить();}
    public boolean содержит(ГорячаяКлавиша сочетание){return commands.containsKey(Objects.requireNonNull(сочетание));}
    public int количество(){return commands.size();}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public List<ГорячаяКлавиша> сочетания(){return List.copyOf(commands.keySet());}
}
