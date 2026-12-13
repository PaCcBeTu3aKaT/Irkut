package иркут.сеть;

import com.sun.net.httpserver.HttpExchange;
import иркут.данные.УзелДанных;
import иркут.данные.ФорматJson;
import иркут.рантайм.IrkutMetadata;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Контекст входящего запроса на встроенном {@link СерверHttp}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.сеть")
public final class ОбменHttp {
    private final HttpExchange exchange;
    private byte[] cachedBody;

    ОбменHttp(HttpExchange exchange) {
        this.exchange = Objects.requireNonNull(exchange);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String метод() {
        return exchange.getRequestMethod();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String путь() {
        return exchange.getRequestURI().getPath();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String строка_запроса() {
        String q = exchange.getRequestURI().getRawQuery();
        return q == null ? "" : q;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String заголовок(String имя) {
        String val = exchange.getRequestHeaders().getFirst(Objects.requireNonNull(имя, "имя"));
        return val == null ? "" : val;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public byte[] тело_байты() throws IOException {
        if (cachedBody == null) {
            try (var in = exchange.getRequestBody()) {
                cachedBody = in.readAllBytes();
            }
        }
        return cachedBody.clone();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String тело_текст() throws IOException {
        return new String(тело_байты(), StandardCharsets.UTF_8);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public УзелДанных тело_json() throws IOException {
        return ФорматJson.разобрать(тело_текст());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void заголовок_ответа(String имя, String значение) {
        exchange.getResponseHeaders().set(Objects.requireNonNull(имя, "имя"), Objects.requireNonNull(значение, "значение"));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void ответить(int код, String текст) throws IOException {
        Objects.requireNonNull(текст, "текст");
        exchange.getResponseHeaders().putIfAbsent("Content-Type", java.util.List.of("text/plain; charset=utf-8"));
        ответить_байтами(код, текст.getBytes(StandardCharsets.UTF_8));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void ответить_json(int код, УзелДанных узел) throws IOException {
        Objects.requireNonNull(узел, "узел");
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        ответить_байтами(код, ФорматJson.записать(узел).getBytes(StandardCharsets.UTF_8));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void ответить_байтами(int код, byte[] байты) throws IOException {
        Objects.requireNonNull(байты, "байты");
        exchange.sendResponseHeaders(код, байты.length == 0 ? -1 : байты.length);
        try (OutputStream out = exchange.getResponseBody()) {
            if (байты.length > 0) {
                out.write(байты);
            }
        }
    }
}
