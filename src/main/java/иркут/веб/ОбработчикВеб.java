package иркут.веб;

import иркут.рантайм.IrkutMetadata;

/**
 * Обработчик HTTP-маршрута.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.веб")
@FunctionalInterface
public interface ОбработчикВеб {
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    void обработать(КонтекстЗапроса контекст) throws Exception;
}
