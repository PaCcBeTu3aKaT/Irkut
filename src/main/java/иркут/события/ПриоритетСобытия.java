package иркут.события;

import иркут.рантайм.IrkutMetadata;

/**
 * Приоритет доставки события подписчикам (от высшего к наблюдателям).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.события")
public enum ПриоритетСобытия {
    ВЫСШИЙ,
    ВЫСОКИЙ,
    ОБЫЧНЫЙ,
    НИЗКИЙ,
    НАБЛЮДАТЕЛЬ
}
