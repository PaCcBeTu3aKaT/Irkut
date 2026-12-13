package иркут.ресурсы;

import иркут.рантайм.IrkutMetadata;

/**
 * Состояние загрузки ресурса в {@link МенеджерРесурсов}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.ресурсы")
public enum СостояниеРесурса {
    НЕ_ЗАГРУЖЕН,
    ЗАГРУЖАЕТСЯ,
    ГОТОВ,
    ОШИБКА,
    ВЫГРУЖЕН
}
