package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.цвета.*;
import иркут.ввод.Клавиша;
/** Горизонтальная область для подписей, индикаторов прогресса и других элементов. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class СтрокаСостояния extends Контейнер {
    public СтрокаСостояния(){super(Компоновка.ГОРИЗОНТАЛЬНАЯ);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Надпись добавить_надпись(String текст){var e=new Надпись(текст);добавить(e);return e;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ПолосаПрогресса добавить_прогресс(double значение){var e=new ПолосаПрогресса(значение);добавить(e);return e;}
}
