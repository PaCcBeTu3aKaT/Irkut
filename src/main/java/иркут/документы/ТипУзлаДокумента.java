package иркут.документы;

import иркут.рантайм.IrkutMetadata;

/**
 * Тип структурного блока документа {@link Документ}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.документы")
public enum ТипУзлаДокумента {
    ЗАГОЛОВОК,
    АБЗАЦ,
    СПИСОК,
    КОД,
    ЦИТАТА,
    ТАБЛИЦА,
    РАЗДЕЛИТЕЛЬ
}
