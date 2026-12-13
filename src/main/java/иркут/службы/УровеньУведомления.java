package иркут.службы;

import иркут.рантайм.IrkutMetadata;

/** Уровень важности прикладного или системного уведомления. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.службы")
public enum УровеньУведомления {
    ИНФО,
    УСПЕХ,
    ПРЕДУПРЕЖДЕНИЕ,
    ОШИБКА
}
