package иркут.веб;

import иркут.данные.УзелДанных;
import иркут.данные.ФорматJson;
import иркут.рантайм.IrkutMetadata;
import иркут.сеть.ОбменHttp;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Контекст обработки HTTP-запроса для маршрутизатора и посредников.
 * Работает как поверх реального {@link ОбменHttp}, так и в автономном (in-memory) режиме для тестирования.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.веб")
public final class КонтекстЗапроса {
    private final ОбменHttp exchange;
    private final String method;
    private final String path;
    private final ПараметрыЗапроса query;
    private final Map<String, String> reqHeaders;
    private final byte[] syntheticBody;
    private final Map<String, String> pathParams = new LinkedHashMap<>();
    private final Map<String, Object> attributes = new LinkedHashMap<>();

    private int responseCode = 200;
    private byte[] responseBytes = new byte[0];
    private final Map<String, String> syntheticRespHeaders = new LinkedHashMap<>();
    private boolean contentTypeSet;
    private boolean sent;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public КонтекстЗапроса(ОбменHttp обмен) {
        this.exchange = Objects.requireNonNull(обмен, "обмен");
        this.method = обмен.метод();
        this.path = обмен.путь();
        this.query = ПараметрыЗапроса.разобрать(обмен.строка_запроса());
        this.reqHeaders = Map.of();
        this.syntheticBody = null;
    }

    private КонтекстЗапроса(String метод, String путь, String запрос, Map<String, String> заголовки, byte[] тело) {
        this.exchange = null;
        this.method = Objects.requireNonNull(метод, "метод");
        this.path = Objects.requireNonNull(путь, "путь");
        this.query = ПараметрыЗапроса.разобрать(Objects.requireNonNull(запрос, "запрос"));
        this.reqHeaders = Map.copyOf(Objects.requireNonNull(заголовки, "заголовки"));
        this.syntheticBody = тело == null ? new byte[0] : тело.clone();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static КонтекстЗапроса тестовый(String метод, String путь) {
        return new КонтекстЗапроса(метод, путь, "", Map.of(), new byte[0]);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static КонтекстЗапроса тестовый(String метод, String путь, String строка_запроса, Map<String, String> заголовки, byte[] тело) {
        return new КонтекстЗапроса(метод, путь, строка_запроса, заголовки, тело);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String метод() { return method; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String путь() { return path; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараметрыЗапроса параметры_запроса() { return query; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean есть_параметр(String имя) {
        return pathParams.containsKey(Objects.requireNonNull(имя, "имя"));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String параметр(String имя) {
        return pathParams.getOrDefault(Objects.requireNonNull(имя, "имя"), "");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String параметр(String имя, String по_умолчанию) {
        Objects.requireNonNull(по_умолчанию, "по_умолчанию");
        return pathParams.getOrDefault(Objects.requireNonNull(имя, "имя"), по_умолчанию);
    }

    void установить_параметры_пути(Map<String, String> значения) {
        pathParams.clear();
        pathParams.putAll(значения);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String заголовок(String имя) {
        Objects.requireNonNull(имя, "имя");
        if (exchange != null) return exchange.заголовок(имя);
        for (Map.Entry<String, String> e : reqHeaders.entrySet()) {
            if (e.getKey().equalsIgnoreCase(имя)) return e.getValue();
        }
        return "";
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Map<String, String> все_куки() {
        return Куки.разобрать_заголовок(заголовок("Cookie"));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String куки(String имя) {
        return все_куки().getOrDefault(Objects.requireNonNull(имя, "имя"), "");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public byte[] тело_байты() throws IOException {
        return exchange != null ? exchange.тело_байты() : syntheticBody.clone();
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
    public void атрибут(String ключ, Object значение) {
        attributes.put(Objects.requireNonNull(ключ, "ключ"), значение);
    }

    public Object атрибут(String ключ) {
        return attributes.get(Objects.requireNonNull(ключ, "ключ"));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void заголовок_ответа(String имя, String значение) {
        Objects.requireNonNull(имя, "имя");
        Objects.requireNonNull(значение, "значение");
        if ("Content-Type".equalsIgnoreCase(имя)) {
            this.contentTypeSet = true;
        }
        if (exchange != null) {
            exchange.заголовок_ответа(имя, значение);
        } else {
            syntheticRespHeaders.put(имя, значение);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void установить_куки(Куки куки) {
        Objects.requireNonNull(куки, "куки");
        заголовок_ответа("Set-Cookie", куки.заголовок());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void ответить(int код, String текст) throws IOException {
        Objects.requireNonNull(текст, "текст");
        if (!contentTypeSet) {
            заголовок_ответа("Content-Type", "text/plain; charset=utf-8");
        }
        ответить_байтами(код, текст.getBytes(StandardCharsets.UTF_8));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void ответить_html(int код, String html) throws IOException {
        Objects.requireNonNull(html, "html");
        заголовок_ответа("Content-Type", "text/html; charset=utf-8");
        ответить_байтами(код, html.getBytes(StandardCharsets.UTF_8));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void ответить_json(int код, УзелДанных узел) throws IOException {
        Objects.requireNonNull(узел, "узел");
        заголовок_ответа("Content-Type", "application/json; charset=utf-8");
        ответить_байтами(код, ФорматJson.записать(узел).getBytes(StandardCharsets.UTF_8));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void ответить_байтами(int код, byte[] байты) throws IOException {
        Objects.requireNonNull(байты, "байты");
        this.responseCode = код;
        this.sent = true;
        if (exchange != null) {
            exchange.ответить_байтами(код, байты);
        } else {
            this.responseBytes = байты.clone();
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void перенаправить(String адрес, int код) throws IOException {
        Objects.requireNonNull(адрес, "адрес");
        заголовок_ответа("Location", адрес);
        ответить_байтами(код, new byte[0]);
    }

    public boolean отправлено() { return sent; }
    public int код_ответа() { return responseCode; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String ответ_текст() {
        return new String(responseBytes, StandardCharsets.UTF_8);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String ответ_заголовок(String имя) {
        return syntheticRespHeaders.getOrDefault(Objects.requireNonNull(имя, "имя"), "");
    }
}
