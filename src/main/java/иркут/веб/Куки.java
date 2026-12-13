package иркут.веб;

import иркут.рантайм.IrkutMetadata;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Представление HTTP Cookie с сериализацией в {@code Set-Cookie} и разбором входящего заголовка {@code Cookie}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.веб")
public final class Куки {
    private final String name;
    private final String value;
    private String path = "/";
    private String domain = "";
    private long maxAge = -1L;
    private boolean httpOnly = true;
    private boolean secure;
    private String sameSite = "Lax";

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public Куки(String имя, String значение) {
        this.name = Objects.requireNonNull(имя, "имя").trim();
        if (this.name.isEmpty() || this.name.indexOf('=') >= 0 || this.name.indexOf(';') >= 0) {
            throw new IllegalArgumentException("Некорректное имя cookie: " + имя);
        }
        this.value = Objects.requireNonNull(значение, "значение");
        if (this.value.indexOf(';') >= 0 || this.value.indexOf('\n') >= 0 || this.value.indexOf('\r') >= 0) {
            throw new IllegalArgumentException("Недопустимый символ в значении cookie");
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String имя() { return name; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String значение() { return value; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String путь() { return path; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Куки путь(String путь) {
        this.path = Objects.requireNonNull(путь, "путь");
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String домен() { return domain; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Куки домен(String домен) {
        this.domain = Objects.requireNonNull(домен, "домен");
        return this;
    }

    public long возраст_сек() { return maxAge; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Куки возраст_сек(long секунд) {
        this.maxAge = секунд;
        return this;
    }

    public boolean запретить_скрипты() { return httpOnly; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Куки запретить_скрипты(boolean значение) {
        this.httpOnly = значение;
        return this;
    }

    public boolean только_защищённый() { return secure; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Куки только_защищённый(boolean значение) {
        this.secure = значение;
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String межсайтовая_политика() { return sameSite; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Куки межсайтовая_политика(String политика) {
        this.sameSite = Objects.requireNonNull(политика, "политика");
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String заголовок() {
        StringBuilder sb = new StringBuilder();
        sb.append(name).append('=').append(value);
        if (!path.isEmpty()) sb.append("; Path=").append(path);
        if (!domain.isEmpty()) sb.append("; Domain=").append(domain);
        if (maxAge >= 0L) sb.append("; Max-Age=").append(maxAge);
        if (httpOnly) sb.append("; HttpOnly");
        if (secure) sb.append("; Secure");
        if (!sameSite.isEmpty()) sb.append("; SameSite=").append(sameSite);
        return sb.toString();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static Map<String, String> разобрать_заголовок(String строка_куки) {
        Objects.requireNonNull(строка_куки, "строка_куки");
        Map<String, String> result = new LinkedHashMap<>();
        if (строка_куки.isBlank()) return Map.of();
        for (String pair : строка_куки.split(";")) {
            int eq = pair.indexOf('=');
            if (eq > 0) {
                String k = pair.substring(0, eq).trim();
                String v = pair.substring(eq + 1).trim();
                if (!k.isEmpty()) {
                    result.put(k, v);
                }
            }
        }
        return Map.copyOf(result);
    }
}
