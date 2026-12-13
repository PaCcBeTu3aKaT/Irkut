package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.цвета.*;
import иркут.ввод.Клавиша;
/** Горизонтальная или вертикальная панель инструментов. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class ПанельИнструментов extends Контейнер {
    public ПанельИнструментов(){this(false);}
    public ПанельИнструментов(boolean вертикальная){super(вертикальная?Компоновка.ВЕРТИКАЛЬНАЯ:Компоновка.ГОРИЗОНТАЛЬНАЯ);}
    public boolean вертикальная(){return компоновка()==Компоновка.ВЕРТИКАЛЬНАЯ;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public КнопкаКоманды добавить_команду(КомандаИнтерфейса команда){var b=new КнопкаКоманды(команда);добавить(b);return b;}
}
