package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.цвета.*;
import иркут.ввод.Клавиша;
/** Кнопка, использующая общий текст и доступность команды. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class КнопкаКоманды extends Элемент {
    private final КомандаИнтерфейса command;
    public КнопкаКоманды(КомандаИнтерфейса команда){command=Objects.requireNonNull(команда);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public КомандаИнтерфейса команда(){return command;}
    public boolean нажать(){return активен()&&command.выполнить();}
}
