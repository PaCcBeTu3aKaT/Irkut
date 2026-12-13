package иркут.приложения;
import иркут.рантайм.IrkutMetadata;
import java.util.Optional;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.приложения")
public interface СредаПриложения {
    void открыть(ОкноПриложения window);
    void закрыть(ОкноПриложения window);
    void обновить(ОкноПриложения window);
    void активировать(ОкноПриложения window);
    void свернуть(ОкноПриложения window,boolean value);
    void развернуть(ОкноПриложения window,boolean value);
    void полноэкранный(ОкноПриложения window,boolean value);
    void выполнить_позже(Runnable action);
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") БуферОбмена буфер_обмена();
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") РезультатФайловогоДиалога выбрать_файлы(ФайловыйДиалог dialog);
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") РезультатФайловогоДиалога выбрать_файлы(ФайловыйДиалог dialog,ОкноПриложения owner);
    void завершить(Optional<Throwable> failure);
}
