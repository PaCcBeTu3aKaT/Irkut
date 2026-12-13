package иркут.службы;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/** Неизменяемая запись уведомления для пользователя или журнала событий. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.службы")
public final class Уведомление {
    private final long идентификатор;
    private final String заголовок;
    private final String текст;
    private final УровеньУведомления уровень;
    private final long времяМс;
    private final boolean прочитано;

    Уведомление(long идентификатор, String заголовок, String текст, УровеньУведомления уровень, long времяМс, boolean прочитано) {
        this.идентификатор = идентификатор;
        this.заголовок = Objects.requireNonNull(заголовок, "заголовок");
        this.текст = Objects.requireNonNull(текст, "текст");
        this.уровень = Objects.requireNonNull(уровень, "уровень");
        this.времяМс = времяМс;
        this.прочитано = прочитано;
    }

    Уведомление какПрочитанное() {
        return прочитано ? this : new Уведомление(идентификатор, заголовок, текст, уровень, времяМс, true);
    }

    public long идентификатор() { return идентификатор; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String заголовок() { return заголовок; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String текст() { return текст; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public УровеньУведомления уровень() { return уровень; }

    public long время_мс() { return времяМс; }
    public boolean прочитано() { return прочитано; }
}
