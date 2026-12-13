package иркут.графика.векторная;

import иркут.рантайм.IrkutMetadata;

/**
 * Тип примитива векторного SVG-документа.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.графика.векторная")
public enum ВидФигуры {
    ПРЯМОУГОЛЬНИК,
    КРУГ,
    ЭЛЛИПС,
    ЛИНИЯ,
    МНОГОУГОЛЬНИК,
    ПУТЬ,
    ТЕКСТ,
    ГРУППА
}
