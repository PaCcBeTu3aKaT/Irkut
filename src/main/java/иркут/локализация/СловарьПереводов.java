package иркут.локализация;

import иркут.данные.УзелДанных;
import иркут.данные.ФорматJson;
import иркут.рантайм.IrkutMetadata;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Словарь переводов и форм множественного числа для одного языка.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.локализация")
public final class СловарьПереводов {
    private final String language;
    private final Map<String, String> entries = new LinkedHashMap<>();
    private final Map<String, EnumMap<КатегорияЧисла, String>> plurals = new LinkedHashMap<>();

    public СловарьПереводов(String язык) {
        this.language = normalizeLanguage(язык);
    }

    static String normalizeLanguage(String lang) {
        Objects.requireNonNull(lang, "язык");
        String norm = lang.trim().replace('_', '-');
        if (norm.isEmpty()) {
            throw new IllegalArgumentException("Пустой код языка");
        }
        return norm;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static СловарьПереводов из_json(String язык, String json) {
        УзелДанных root = ФорматJson.разобрать(json);
        if (!root.объект_ли()) {
            throw new IllegalArgumentException("Корень словаря локализации должен быть JSON-объектом");
        }
        СловарьПереводов dict = new СловарьПереводов(язык);
        loadInto("", root, dict);
        return dict;
    }

    private static void loadInto(String prefix, УзелДанных node, СловарьПереводов dict) {
        for (String key : node.ключи()) {
            String fullKey = prefix.isEmpty() ? key : prefix + "." + key;
            УзелДанных child = node.поле(key);
            if (child.строка_ли()) {
                dict.добавить(fullKey, child.строка());
            } else if (child.объект_ли()) {
                if (isPluralObject(child)) {
                    dict.добавить_множественное(
                            fullKey,
                            child.найти("один") != null ? child.поле("один").строка("") : "",
                            child.найти("несколько") != null ? child.поле("несколько").строка("") : "",
                            child.найти("много") != null ? child.поле("много").строка("") : "",
                            child.найти("другое") != null ? child.поле("другое").строка("") : ""
                    );
                } else {
                    loadInto(fullKey, child, dict);
                }
            }
        }
    }

    private static boolean isPluralObject(УзелДанных obj) {
        return obj.есть("один") || obj.есть("несколько") || obj.есть("много") || obj.есть("другое");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String язык() { return language; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public СловарьПереводов добавить(String ключ, String текст) {
        Objects.requireNonNull(ключ, "ключ");
        if (ключ.isBlank()) throw new IllegalArgumentException("Пустой ключ перевода");
        entries.put(ключ, Objects.requireNonNull(текст, "текст"));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public СловарьПереводов добавить_множественное(
            String ключ,
            String один,
            String несколько,
            String много,
            String другое) {
        Objects.requireNonNull(ключ, "ключ");
        if (ключ.isBlank()) throw new IllegalArgumentException("Пустой ключ перевода");
        EnumMap<КатегорияЧисла, String> map = new EnumMap<>(КатегорияЧисла.class);
        if (один != null && !один.isEmpty()) map.put(КатегорияЧисла.ОДИН, один);
        if (несколько != null && !несколько.isEmpty()) map.put(КатегорияЧисла.НЕСКОЛЬКО, несколько);
        if (много != null && !много.isEmpty()) map.put(КатегорияЧисла.МНОГО, много);
        if (другое != null && !другое.isEmpty()) map.put(КатегорияЧисла.ДРУГОЕ, другое);
        plurals.put(ключ, map);
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public String найти(String ключ) {
        return entries.get(Objects.requireNonNull(ключ, "ключ"));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public String найти_множественное(String ключ, long число) {
        EnumMap<КатегорияЧисла, String> map = plurals.get(Objects.requireNonNull(ключ, "ключ"));
        if (map == null || map.isEmpty()) {
            return null;
        }
        КатегорияЧисла cat = ПравилаЧисла.выбрать(language, число);
        String form = map.get(cat);
        if (form != null) return form;
        form = map.get(КатегорияЧисла.ДРУГОЕ);
        if (form != null) return form;
        return map.values().iterator().next();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<String> ключи() {
        return List.copyOf(entries.keySet());
    }
}
