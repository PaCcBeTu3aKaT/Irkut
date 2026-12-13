package иркут.диагностика;

import иркут.рантайм.IrkutMetadata;

/**
 * Уровень важности сообщений журнала {@link Журнал}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.диагностика")
public enum УровеньЛога {
    ТРАССИРОВКА,
    ОТЛАДКА,
    ИНФО,
    ПРЕДУПРЕЖДЕНИЕ,
    ОШИБКА,
    ОТКЛЮЧЕНО
}
