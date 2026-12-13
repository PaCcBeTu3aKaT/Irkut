package иркут.локализация;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Многоязычный диспетчер локализации с цепочкой резервных языков, подстановкой аргументов и множественными формами.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.локализация")
public final class Локализатор {
    private final Map<String, СловарьПереводов> dictionaries = new LinkedHashMap<>();
    private volatile String currentLanguage;
    private volatile String fallbackLanguage;

    public Локализатор(String язык_по_умолчанию) {
        String norm = СловарьПереводов.normalizeLanguage(язык_по_умолчанию);
        this.currentLanguage = norm;
        this.fallbackLanguage = norm;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String текущий_язык() { return currentLanguage; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String запасной_язык() { return fallbackLanguage; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void переключить(String язык) {
        this.currentLanguage = СловарьПереводов.normalizeLanguage(язык);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void запасной_язык(String язык) {
        this.fallbackLanguage = СловарьПереводов.normalizeLanguage(язык);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public synchronized Локализатор добавить(СловарьПереводов словарь) {
        Objects.requireNonNull(словарь, "словарь");
        dictionaries.put(словарь.язык().toLowerCase(Locale.ROOT), словарь);
        return this;
    }

    private synchronized List<СловарьПереводов> chain() {
        List<СловарьПереводов> order = new ArrayList<>();
        addChainFor(currentLanguage, order);
        addChainFor(fallbackLanguage, order);
        return order;
    }

    private void addChainFor(String lang, List<СловарьПереводов> out) {
        String lower = lang.toLowerCase(Locale.ROOT);
        СловарьПереводов exact = dictionaries.get(lower);
        if (exact != null && !out.contains(exact)) {
            out.add(exact);
        }
        String base = ПравилаЧисла.baseLanguage(lower);
        if (!base.equals(lower)) {
            СловарьПереводов baseDict = dictionaries.get(base);
            if (baseDict != null && !out.contains(baseDict)) {
                out.add(baseDict);
            }
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String текст(String ключ) {
        Objects.requireNonNull(ключ, "ключ");
        for (СловарьПереводов d : chain()) {
            String found = d.найти(ключ);
            if (found != null) {
                return found;
            }
        }
        return ключ;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String формат(String ключ, Object... аргументы) {
        String pattern = текст(ключ);
        if (аргументы == null || аргументы.length == 0) {
            return pattern;
        }
        String result = pattern;
        for (int i = 0; i < аргументы.length; i++) {
            result = result.replace("{" + i + "}", String.valueOf(аргументы[i]));
        }
        return result;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String формат_именованный(String ключ, Map<String, ?> значения) {
        Objects.requireNonNull(значения, "значения");
        String result = текст(ключ);
        for (Map.Entry<String, ?> e : значения.entrySet()) {
            result = result.replace("{" + e.getKey() + "}", String.valueOf(e.getValue()));
        }
        return result;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String множественное(String ключ, long число) {
        Objects.requireNonNull(ключ, "ключ");
        for (СловарьПереводов d : chain()) {
            String form = d.найти_множественное(ключ, число);
            if (form != null) {
                return form.replace("{число}", Long.toString(число))
                        .replace("{0}", Long.toString(число));
            }
        }
        return ключ + " (" + число + ")";
    }
}
