package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.цвета.*;
import иркут.ввод.Клавиша;
/** Переиспользуемое действие с единым состоянием для кнопок, меню и клавиатуры. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class КомандаИнтерфейса {
    private final Свойство<String> text;
    private final Свойство<Boolean> enabled=Свойство.логическое(true);
    private Runnable action;
    private boolean running;
    public КомандаИнтерфейса(String текст,Runnable действие){text=Свойство.текстовое(текст);action=Objects.requireNonNull(действие);}
    public КомандаИнтерфейса(String текст){this(текст,()->{});}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String текст(){return text.значение();}
    public void текст(String значение){text.значение(значение);}
    public boolean доступна(){return enabled.значение();}
    public void доступна(boolean значение){enabled.значение(значение);}
    public void действие(Runnable обработчик){action=Objects.requireNonNull(обработчик);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Свойство<String> свойство_текста(){return text;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Свойство<Boolean> свойство_доступности(){return enabled;}
    /** Возвращает ложь для отключённой команды или рекурсивного вызова той же команды. */
    public boolean выполнить(){if(!доступна()||running)return false;running=true;try{action.run();return true;}finally{running=false;}}
}
