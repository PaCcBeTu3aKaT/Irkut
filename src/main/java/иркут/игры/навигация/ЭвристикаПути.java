package иркут.игры.навигация;

import иркут.рантайм.IrkutMetadata;

/**
 * Эвристическая оценка расстояния до цели для алгоритма поиска пути A*.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.навигация")
public enum ЭвристикаПути {
    МАНХЭТТЕН,
    ЕВКЛИДОВА,
    ЧЕБЫШЁВА,
    ОКТИЛЬНАЯ
}
