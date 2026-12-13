package иркут.валидация;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Неизменяемое описание одной ошибки валидации с путём к полю, машинным кодом и текстом.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.валидация")
public final class ОшибкаВалидации {
    private final String field;
    private final String code;
    private final String message;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public ОшибкаВалидации(String поле, String код, String сообщение) {
        this.field = Objects.requireNonNull(поле, "поле");
        this.code = Objects.requireNonNull(код, "код");
        this.message = Objects.requireNonNull(сообщение, "сообщение");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String поле() { return field; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String код() { return code; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String сообщение() { return message; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String форматировать() {
        return field + ": " + message + " [" + code + "]";
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof ОшибкаВалидации other)) return false;
        return field.equals(other.field) && code.equals(other.code) && message.equals(other.message);
    }

    @Override
    public int hashCode() {
        return Objects.hash(field, code, message);
    }

    @Override
    public String toString() {
        return форматировать();
    }
}
