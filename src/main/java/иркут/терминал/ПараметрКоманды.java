package иркут.терминал;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Описание флага или опции со значением для разбора аргументов командной строки.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.терминал")
public final class ПараметрКоманды {
    private final String shortName;
    private final String longName;
    private final boolean flag;
    private final String description;
    private boolean required;
    private String defaultValue = "";

    private ПараметрКоманды(String shortName, String longName, boolean flag, String description) {
        this.shortName = shortName == null ? "" : shortName.trim();
        this.longName = Objects.requireNonNull(longName, "длинное_имя").trim();
        if (this.longName.isEmpty()) {
            throw new IllegalArgumentException("Длинное имя параметра не может быть пустым");
        }
        if (this.shortName.length() > 1) {
            throw new IllegalArgumentException("Короткое имя параметра — не более 1 символа: " + this.shortName);
        }
        this.flag = flag;
        this.description = Objects.requireNonNull(description, "описание");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ПараметрКоманды флаг(String короткое_имя, String длинное_имя, String описание) {
        return new ПараметрКоманды(короткое_имя, длинное_имя, true, описание);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ПараметрКоманды опция(String короткое_имя, String длинное_имя, String описание) {
        return new ПараметрКоманды(короткое_имя, длинное_имя, false, описание);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String короткое_имя() { return shortName; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String длинное_имя() { return longName; }

    public boolean это_флаг() { return flag; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String описание() { return description; }

    public boolean обязательный() { return required; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрКоманды обязательный(boolean значение) {
        if (flag && значение) {
            throw new IllegalArgumentException("Флаг не может быть обязательным параметром со значением");
        }
        this.required = значение;
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String по_умолчанию() { return defaultValue; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ПараметрКоманды по_умолчанию(String значение) {
        this.defaultValue = Objects.requireNonNull(значение, "значение");
        return this;
    }
}
