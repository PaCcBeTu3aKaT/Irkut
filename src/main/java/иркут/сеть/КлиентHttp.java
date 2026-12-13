package иркут.сеть;

import иркут.данные.УзелДанных;
import иркут.потоки.АсинхроннаяЗадача;
import иркут.потоки.ИсполнительЗадач;
import иркут.рантайм.IrkutMetadata;
import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;

/**
 * Синхронный и асинхронный HTTP/HTTPS-клиент поверх стандартного {@link HttpClient} JDK 27.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.сеть")
public final class КлиентHttp {
    private final HttpClient client;

    private КлиентHttp(HttpClient client) {
        this.client = client;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static КлиентHttp по_умолчанию() {
        return с_таймаутом(15_000L);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static КлиентHttp с_таймаутом(long подключение_мс) {
        if (подключение_мс < 1) {
            throw new IllegalArgumentException("Таймаут подключения должен быть >= 1 мс");
        }
        HttpClient built = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(подключение_мс))
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();
        return new КлиентHttp(built);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ОтветHttp отправить(ЗапросHttp запрос) throws IOException {
        Objects.requireNonNull(запрос, "запрос");
        HttpRequest req = toJavaRequest(запрос);
        try {
            HttpResponse<byte[]> resp = client.send(req, HttpResponse.BodyHandlers.ofByteArray());
            return new ОтветHttp(resp.statusCode(), resp.headers().map(), resp.body());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IOException("HTTP-запрос прерван", interrupted);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public АсинхроннаяЗадача<ОтветHttp> отправить_асинхронно(ЗапросHttp запрос, ИсполнительЗадач исполнитель) {
        Objects.requireNonNull(запрос, "запрос");
        Objects.requireNonNull(исполнитель, "исполнитель");
        return исполнитель.вычислить(() -> {
            try {
                return отправить(запрос);
            } catch (IOException e) {
                throw new RuntimeException("Ошибка HTTP-запроса: " + e.getMessage(), e);
            }
        });
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ОтветHttp гет(String url) throws IOException {
        return отправить(ЗапросHttp.гет(url));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ОтветHttp пост_json(String url, УзелДанных тело) throws IOException {
        return отправить(ЗапросHttp.пост(url).тело_json(тело));
    }

    private static HttpRequest toJavaRequest(ЗапросHttp req) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(req.адрес())
                .timeout(Duration.ofMillis(req.таймаут_мс()));
        for (Map.Entry<String, String> h : req.заголовки().entrySet()) {
            builder.header(h.getKey(), h.getValue());
        }
        byte[] payload = req.тело_байты();
        HttpRequest.BodyPublisher pub = payload.length == 0
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofByteArray(payload);
        builder.method(req.метод().name(), pub);
        return builder.build();
    }
}
