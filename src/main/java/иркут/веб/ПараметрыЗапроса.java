package иркут.веб;

import иркут.рантайм.IrkutMetadata;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Удобный доступ к URL query-параметрам и их кодированию/декодированию в UTF-8.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.веб")
public final class ПараметрыЗапроса {
    private static final ПараметрыЗапроса EMPTY = new ПараметрыЗапроса(Map.of());

    private final Map<String, List<String>> params;

    private ПараметрыЗапроса(Map<String, List<String>> params) {
        this.params = params;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПараметрыЗапроса пустые() {
        return EMPTY;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ПараметрыЗапроса разобрать(String строка_запроса) {
        Objects.requireNonNull(строка_запроса, "строка_запроса");
        String q = строка_запроса.startsWith("?") ? строка_запроса.substring(1) : строка_запроса;
        if (q.isEmpty()) return EMPTY;
        Map<String, List<String>> map = new LinkedHashMap<>();
        for (String pair : q.split("&")) {
            if (pair.isEmpty()) continue;
            int eq = pair.indexOf('=');
            String key = URLDecoder.decode(eq >= 0 ? pair.substring(0, eq) : pair, StandardCharsets.UTF_8);
            String val = eq >= 0 ? URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8) : "";
            map.computeIfAbsent(key, k -> new ArrayList<>()).add(val);
        }
        Map<String, List<String>> frozen = new LinkedHashMap<>();
        map.forEach((k, v) -> frozen.put(k, List.copyOf(v)));
        return new ПараметрыЗапроса(Collections.unmodifiableMap(frozen));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String закодировать(Map<String, String> параметры) {
        Objects.requireNonNull(параметры, "параметры");
        if (параметры.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : параметры.entrySet()) {
            if (sb.length() > 0) sb.append('&');
            sb.append(URLEncoder.encode(Objects.requireNonNull(e.getKey()), StandardCharsets.UTF_8));
            sb.append('=');
            sb.append(URLEncoder.encode(Objects.requireNonNull(e.getValue()), StandardCharsets.UTF_8));
        }
        return sb.toString();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean есть(String имя) {
        return params.containsKey(Objects.requireNonNull(имя, "имя"));
    }

    public int размер() {
        return params.size();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<String> ключи() {
        return List.copyOf(params.keySet());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public List<String> все(String имя) {
        List<String> list = params.get(Objects.requireNonNull(имя, "имя"));
        return list == null ? List.of() : list;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String строка(String имя, String по_умолчанию) {
        Objects.requireNonNull(по_умолчанию, "по_умолчанию");
        List<String> list = params.get(Objects.requireNonNull(имя, "имя"));
        return (list == null || list.isEmpty()) ? по_умолчанию : list.get(0);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String строка(String имя) {
        return строка(имя, "");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public long целое(String имя, long по_умолчанию) {
        String s = строка(имя, "");
        if (s.isEmpty()) return по_умолчанию;
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException bad) {
            return по_умолчанию;
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean логическое(String имя, boolean по_умолчанию) {
        String s = строка(имя, "");
        if (s.isEmpty()) return по_умолчанию;
        return switch (s.toLowerCase(java.util.Locale.ROOT)) {
            case "1", "true", "да", "истина", "yes", "on" -> true;
            case "0", "false", "нет", "ложь", "no", "off" -> false;
            default -> по_умолчанию;
        };
    }
}
