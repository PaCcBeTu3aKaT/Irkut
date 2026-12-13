package иркут.игры.сцены;

import иркут.рантайм.IrkutMetadata;

/**
 * Визуальный эффект перехода между игровыми сценами.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.сцены")
public enum ВидПерехода {
    МГНОВЕННЫЙ,
    ЗАТЕМНЕНИЕ,
    СДВИГ_ВЛЕВО,
    СДВИГ_ВПРАВО,
    СДВИГ_ВВЕРХ,
    СДВИГ_ВНИЗ
}
