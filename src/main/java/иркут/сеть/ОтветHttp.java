package иркут.сеть;

import иркут.данные.УзелДанных;
import иркут.данные.ФорматJson;
import иркут.рантайм.IrkutMetadata;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Неизменяемый ответ на HTTP-запрос.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.сеть")
public final class ОтветHttp {
    private final int statusCode;
    private final Map<String, List<String>> headers;
    private final byte[] body;

    ОтветHttp(int statusCode, Map<String, List<String>> headers, byte[] body) {
        this.statusCode = statusCode;
        this.headers = Map.copyOf(headers);
        this.body = Objects.requireNonNull(body, "тело");
    }

    public int код() { return statusCode; }
    public boolean успешен() { return statusCode >= 200 && statusCode < 300; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Map<String, List<String>> заголовки() { return headers; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String заголовок(String имя) {
        Objects.requireNonNull(имя, "имя");
        for (Map.Entry<String, List<String>> e : headers.entrySet()) {
            if (e.getKey() != null && e.getKey().equalsIgnoreCase(имя) && !e.getValue().isEmpty()) {
                return e.getValue().get(0);
            }
        }
        return "";
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public byte[] тело_байты() {
        return body.clone();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String тело_текст() {
        return new String(body, StandardCharsets.UTF_8);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public УзелДанных тело_json() {
        return ФорматJson.разобрать(тело_текст());
    }
}
