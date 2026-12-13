package иркут.изображения.форматы;

import иркут.рантайм.IrkutMetadata;

/** Способ очистки области кадра перед отображением следующего кадра GIF. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.изображения.форматы")
public enum СпособОчисткиКадра {
    НЕТ(0, "none"),
    ОСТАВИТЬ(1, "doNotDispose"),
    ФОН(2, "restoreToBackgroundColor"),
    ПРЕДЫДУЩИЙ(3, "restoreToPrevious");

    private final int code;
    private final String gifName;

    СпособОчисткиКадра(int code, String gifName) {
        this.code = code;
        this.gifName = gifName;
    }

    int gifCode() {
        return code;
    }

    String gifName() {
        return gifName;
    }

    static СпособОчисткиКадра fromGifName(String name) {
        if (name == null) return НЕТ;
        return switch (name) {
            case "doNotDispose" -> ОСТАВИТЬ;
            case "restoreToBackgroundColor" -> ФОН;
            case "restoreToPrevious" -> ПРЕДЫДУЩИЙ;
            default -> НЕТ;
        };
    }

    /** Числовой код режима очистки по спецификации GIF89a (0–3). */
    public int код() {
        return code;
    }
}
