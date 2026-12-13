package иркут.сеть;

import иркут.данные.УзелДанных;
import иркут.данные.ФорматJson;
import иркут.рантайм.IrkutMetadata;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Конструктор параметров HTTP-запроса.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.сеть")
public final class ЗапросHttp {
    private final МетодHttp method;
    private final URI uri;
    private final Map<String, String> headers = new LinkedHashMap<>();
    private byte[] body = new byte[0];
    private long timeoutMillis = 15_000L;

    public ЗапросHttp(МетодHttp метод, String url) {
        this.method = Objects.requireNonNull(метод, "метод");
        Objects.requireNonNull(url, "url");
        this.uri = URI.create(url.trim());
        String scheme = this.uri.getScheme();
        if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
            throw new IllegalArgumentException("Поддерживаются только схемы http и https: " + url);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ЗапросHttp гет(String url) { return new ЗапросHttp(МетодHttp.GET, url); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ЗапросHttp пост(String url) { return new ЗапросHttp(МетодHttp.POST, url); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ЗапросHttp пут(String url) { return new ЗапросHttp(МетодHttp.PUT, url); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ЗапросHttp удалить(String url) { return new ЗапросHttp(МетодHttp.DELETE, url); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public МетодHttp метод() { return method; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public URI адрес() { return uri; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Map<String, String> заголовки() { return Map.copyOf(headers); }

    public long таймаут_мс() { return timeoutMillis; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public byte[] тело_байты() { return body.clone(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ЗапросHttp заголовок(String имя, String значение) {
        Objects.requireNonNull(имя, "имя");
        if (имя.isBlank()) {
            throw new IllegalArgumentException("Пустое имя заголовка");
        }
        headers.put(имя, Objects.requireNonNull(значение, "значение"));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ЗапросHttp таймаут(long миллисекунд) {
        if (миллисекунд < 1) {
            throw new IllegalArgumentException("Таймаут должен быть >= 1 мс: " + миллисекунд);
        }
        this.timeoutMillis = миллисекунд;
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ЗапросHttp тело(String текст) {
        Objects.requireNonNull(текст, "текст");
        this.body = текст.getBytes(StandardCharsets.UTF_8);
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ЗапросHttp тело_байты(byte[] байты) {
        this.body = Objects.requireNonNull(байты, "байты").clone();
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ЗапросHttp тело_json(УзелДанных узел) {
        Objects.requireNonNull(узел, "узел");
        this.headers.putIfAbsent("Content-Type", "application/json; charset=utf-8");
        this.body = ФорматJson.записать(узел).getBytes(StandardCharsets.UTF_8);
        return this;
    }
}
