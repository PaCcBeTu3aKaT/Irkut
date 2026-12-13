package иркут.данные;

import иркут.рантайм.IrkutMetadata;

/**
 * Тип значения структурированного узла {@link УзелДанных}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.данные")
public enum ТипДанных {
    ПУСТО,
    ЛОГИЧЕСКОЕ,
    ЦЕЛОЕ,
    ДРОБНОЕ,
    СТРОКА,
    МАССИВ,
    ОБЪЕКТ
}
