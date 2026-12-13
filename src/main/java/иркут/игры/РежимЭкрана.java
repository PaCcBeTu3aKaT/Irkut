package иркут.игры;

import иркут.рантайм.IrkutMetadata;

/**
 * Стратегия масштабирования виртуального игрового экрана в физическое окно.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public enum РежимЭкрана {
    РАСТЯНУТЬ,
    ВПИСАТЬ,
    ЗАПОЛНИТЬ,
    РАСШИРИТЬ,
    ПИКСЕЛЬНЫЙ
}
