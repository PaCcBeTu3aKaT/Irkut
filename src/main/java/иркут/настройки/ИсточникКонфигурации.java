package иркут.настройки;

import иркут.данные.УзелДанных;
import иркут.данные.ФорматJson;
import иркут.рантайм.IrkutMetadata;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Именованный источник параметров конфигурации с приоритетом наложения.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.настройки")
public final class ИсточникКонфигурации {
    private final String name;
    private final int priority;
    private final Map<String, Object> values;

    private ИсточникКонфигурации(String name, int priority, Map<String, Object> values) {
        this.name = Objects.requireNonNull(name, "имя");
        if (name.isBlank()) {
            throw new IllegalArgumentException("Пустое имя источника конфигурации");
        }
        this.priority = priority;
        this.values = Map.copyOf(values);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String имя() { return name; }

    public int приоритет() { return priority; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Map<String, Object> значения() { return values; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ИсточникКонфигурации из_словаря(String имя, int приоритет, Map<String, ?> словарь) {
        Objects.requireNonNull(словарь, "словарь");
        Map<String, Object> flat = new LinkedHashMap<>();
        flattenMap("", словарь, flat);
        return new ИсточникКонфигурации(имя, приоритет, flat);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ИсточникКонфигурации из_узла(String имя, int приоритет, УзелДанных корень) {
        Objects.requireNonNull(корень, "корень");
        if (!корень.объект_ли()) {
            throw new IllegalArgumentException("Ожидался объект УзелДанных для конфигурации");
        }
        Map<String, Object> flat = new LinkedHashMap<>();
        flattenNode("", корень, flat);
        return new ИсточникКонфигурации(имя, приоритет, flat);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ИсточникКонфигурации из_json(String имя, int приоритет, String json) {
        return из_узла(имя, приоритет, ФорматJson.разобрать(json));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ИсточникКонфигурации из_файла_json(String имя, int приоритет, Path путь) throws IOException {
        return из_узла(имя, приоритет, ФорматJson.читать(путь));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ИсточникКонфигурации из_переменных_среды(String имя, int приоритет, String префикс) {
        return из_карты_среды(имя, приоритет, префикс, System.getenv());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ИсточникКонфигурации из_карты_среды(
            String имя,
            int приоритет,
            String префикс,
            Map<String, String> среда) {
        Objects.requireNonNull(префикс, "префикс");
        Objects.requireNonNull(среда, "среда");
        Map<String, Object> out = new LinkedHashMap<>();
        for (Map.Entry<String, String> e : среда.entrySet()) {
            String k = e.getKey();
            if (k != null && k.startsWith(префикс) && k.length() > префикс.length()) {
                String suffix = k.substring(префикс.length());
                while (suffix.startsWith("_")) suffix = suffix.substring(1);
                if (!suffix.isEmpty()) {
                    String dotKey = suffix.toLowerCase(Locale.ROOT).replace('_', '.');
                    out.put(dotKey, parseScalar(e.getValue()));
                }
            }
        }
        return new ИсточникКонфигурации(имя, приоритет, out);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ИсточникКонфигурации из_аргументов(String имя, int приоритет, String[] аргументы) {
        Objects.requireNonNull(аргументы, "аргументы");
        Map<String, Object> out = new LinkedHashMap<>();
        for (String arg : аргументы) {
            if (arg == null || !arg.startsWith("--") || arg.length() <= 2) {
                continue;
            }
            String body = arg.substring(2);
            int eq = body.indexOf('=');
            if (eq > 0) {
                String key = body.substring(0, eq).trim();
                String rawVal = body.substring(eq + 1);
                if (!key.isEmpty()) {
                    out.put(key, parseScalar(rawVal));
                }
            } else if (body.startsWith("без-") && body.length() > 4) {
                out.put(body.substring(4), Boolean.FALSE);
            } else {
                out.put(body, Boolean.TRUE);
            }
        }
        return new ИсточникКонфигурации(имя, приоритет, out);
    }

    private static void flattenMap(String prefix, Map<?, ?> src, Map<String, Object> out) {
        for (Map.Entry<?, ?> e : src.entrySet()) {
            String key = String.valueOf(Objects.requireNonNull(e.getKey(), "ключ"));
            String full = prefix.isEmpty() ? key : prefix + "." + key;
            Object val = e.getValue();
            if (val instanceof Map<?, ?> sub) {
                flattenMap(full, sub, out);
            } else if (val instanceof List<?> list) {
                out.put(full, List.copyOf(list));
            } else if (val != null) {
                out.put(full, val);
            }
        }
    }

    private static void flattenNode(String prefix, УзелДанных node, Map<String, Object> out) {
        switch (node.тип()) {
            case ОБЪЕКТ -> {
                for (String k : node.ключи()) {
                    String full = prefix.isEmpty() ? k : prefix + "." + k;
                    flattenNode(full, node.поле(k), out);
                }
            }
            case МАССИВ -> {
                List<String> items = new java.util.ArrayList<>(node.размер());
                for (УзелДанных item : node.элементы()) {
                    items.add(item.строка_ли() ? item.строка() : item.toString());
                }
                out.put(prefix, List.copyOf(items));
            }
            case ЛОГИЧЕСКОЕ -> out.put(prefix, node.логическое());
            case ЦЕЛОЕ -> out.put(prefix, node.целое());
            case ДРОБНОЕ -> out.put(prefix, node.дробное());
            case СТРОКА -> out.put(prefix, node.строка());
            case ПУСТО -> {}
        }
    }

    private static Object parseScalar(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        if (s.equalsIgnoreCase("true") || s.equalsIgnoreCase("истина")) return Boolean.TRUE;
        if (s.equalsIgnoreCase("false") || s.equalsIgnoreCase("ложь")) return Boolean.FALSE;
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException ignored) {}
        try {
            double d = Double.parseDouble(s);
            if (Double.isFinite(d)) return d;
        } catch (NumberFormatException ignored) {}
        return raw;
    }
}
