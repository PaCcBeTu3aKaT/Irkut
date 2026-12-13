package иркут.ресурсы;

import иркут.рантайм.IrkutMetadata;

/**
 * Функциональный загрузчик ресурса заданного типа из {@link ИсточникРесурсов}.
 */
@FunctionalInterface
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.ресурсы")
public interface ЗагрузчикРесурса<T> {
    T загрузить(String путь, ИсточникРесурсов источник, МенеджерРесурсов менеджер) throws Exception;
}
