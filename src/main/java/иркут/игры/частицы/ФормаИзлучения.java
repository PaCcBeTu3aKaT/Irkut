package иркут.игры.частицы;

import иркут.рантайм.IrkutMetadata;

/**
 * Геометрическая форма области генерации новых частиц.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.частицы")
public enum ФормаИзлучения {
    ТОЧКА,
    ОКРУЖНОСТЬ,
    ПРЯМОУГОЛЬНИК
}
