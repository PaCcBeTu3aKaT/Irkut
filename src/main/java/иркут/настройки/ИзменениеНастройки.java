package иркут.настройки;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Событие изменения параметра в {@link Конфигурация}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.настройки")
public final class ИзменениеНастройки {
    private final String key;
    private final Object oldValue;
    private final Object newValue;

    ИзменениеНастройки(String key, Object oldValue, Object newValue) {
        this.key = Objects.requireNonNull(key, "ключ");
        this.oldValue = oldValue;
        this.newValue = newValue;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String ключ() { return key; }

    public Object старое_значение() { return oldValue; }
    public Object новое_значение() { return newValue; }
}
