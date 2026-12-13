package иркут.локализация;

import иркут.рантайм.IrkutMetadata;

/**
 * Грамматическая категория множественного числа (CLDR).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.локализация")
public enum КатегорияЧисла {
    ОДИН,
    НЕСКОЛЬКО,
    МНОГО,
    ДРУГОЕ
}
