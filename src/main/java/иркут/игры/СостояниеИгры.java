package иркут.игры;

import иркут.рантайм.IrkutMetadata;

/**
 * Состояние жизненного цикла игрового цикла.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public enum СостояниеИгры {
    СОЗДАНА,
    ЗАПУЩЕНА,
    НА_ПАУЗЕ,
    ОСТАНОВЛЕНА
}
