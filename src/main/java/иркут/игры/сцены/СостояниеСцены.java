package иркут.игры.сцены;

import иркут.рантайм.IrkutMetadata;

/**
 * Состояние жизненного цикла игровой сцены.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.сцены")
public enum СостояниеСцены {
    СОЗДАНА,
    ВХОД,
    АКТИВНА,
    ПРИОСТАНОВЛЕНА,
    ВЫХОД,
    ЗАКРЫТА
}
