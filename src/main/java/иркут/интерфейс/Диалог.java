package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class Диалог {
    private final ВидДиалога kind;private final String title,message,initial;
    public Диалог(ВидДиалога kind,String title,String message,String initial){this.kind=Objects.requireNonNull(kind);this.title=Objects.requireNonNull(title);this.message=Objects.requireNonNull(message);this.initial=Objects.requireNonNull(initial);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Диалог сообщение(String title,String message){return new Диалог(ВидДиалога.СООБЩЕНИЕ,title,message,"");}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Диалог подтверждение(String title,String message){return new Диалог(ВидДиалога.ПОДТВЕРЖДЕНИЕ,title,message,"");}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Диалог ввод(String title,String message,String initial){return new Диалог(ВидДиалога.ВВОД,title,message,initial);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Диалог ошибка(String title,String message){return new Диалог(ВидДиалога.ОШИБКА,title,message,"");}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ВидДиалога вид(){return kind;}@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String заголовок(){return title;}@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String сообщение(){return message;}@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String начальное(){return initial;}
}
