package иркут.настройки;

import иркут.данные.ТипДанных;
import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Схема проверки ключей, типов и допустимых границ для {@link Конфигурация}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.настройки")
public final class СхемаНастроек {
    private static final class Правило {
        final String key;
        boolean required;
        ТипДанных expectedType;
        Double minNum;
        Double maxNum;
        List<String> choices;

        Правило(String key) {
            this.key = key;
        }
    }

    private final Map<String, Правило> rules = new LinkedHashMap<>();

    private Правило rule(String key) {
        Objects.requireNonNull(key, "ключ");
        if (key.isBlank()) {
            throw new IllegalArgumentException("Пустой ключ правила");
        }
        return rules.computeIfAbsent(key, Правило::new);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public СхемаНастроек обязательный(String ключ, ТипДанных тип) {
        Objects.requireNonNull(тип, "тип");
        Правило r = rule(ключ);
        r.required = true;
        r.expectedType = тип;
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public СхемаНастроек тип(String ключ, ТипДанных тип) {
        Objects.requireNonNull(тип, "тип");
        rule(ключ).expectedType = тип;
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public СхемаНастроек число_в_диапазоне(String ключ, double минимум, double максимум) {
        if (!Double.isFinite(минимум) || !Double.isFinite(максимум) || максимум < минимум) {
            throw new IllegalArgumentException("Некорректный диапазон для '" + ключ + "'");
        }
        Правило r = rule(ключ);
        r.minNum = минимум;
        r.maxNum = максимум;
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public СхемаНастроек выбор(String ключ, List<String> допустимые) {
        Objects.requireNonNull(допустимые, "допустимые");
        if (допустимые.isEmpty()) {
            throw new IllegalArgumentException("Список допустимых значений пуст");
        }
        rule(ключ).choices = List.copyOf(допустимые);
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public List<String> проверить(Конфигурация конфигурация) {
        Objects.requireNonNull(конфигурация, "конфигурация");
        List<String> errors = new ArrayList<>();
        for (Правило r : rules.values()) {
            if (!конфигурация.есть(r.key)) {
                if (r.required) {
                    errors.add("Отсутствует обязательный параметр: " + r.key);
                }
                continue;
            }
            Object raw = конфигурация.сырое_значение(r.key);
            if (r.expectedType != null && !matchesType(raw, r.expectedType)) {
                errors.add("Неверный тип параметра '" + r.key + "': ожидается " + r.expectedType);
                continue;
            }
            if (r.minNum != null && r.maxNum != null) {
                if (!(raw instanceof Number n)) {
                    errors.add("Ожидалось число для параметра '" + r.key + "'");
                } else {
                    double v = n.doubleValue();
                    if (v < r.minNum || v > r.maxNum) {
                        errors.add("Значение '" + r.key + "' (" + v + ") вне диапазона [" + r.minNum + ", " + r.maxNum + "]");
                    }
                }
            }
            if (r.choices != null) {
                String text = String.valueOf(raw);
                if (!r.choices.contains(text)) {
                    errors.add("Недопустимое значение '" + r.key + "': " + text);
                }
            }
        }
        return List.copyOf(errors);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void проверить_строго(Конфигурация конфигурация) {
        List<String> errors = проверить(конфигурация);
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(String.join("; ", errors));
        }
    }

    private static boolean matchesType(Object val, ТипДанных expected) {
        return switch (expected) {
            case ПУСТО -> val == null;
            case ЛОГИЧЕСКОЕ -> val instanceof Boolean;
            case ЦЕЛОЕ -> val instanceof Integer || val instanceof Long;
            case ДРОБНОЕ -> val instanceof Number;
            case СТРОКА -> val instanceof String;
            case МАССИВ -> val instanceof List<?>;
            case ОБЪЕКТ -> val instanceof Map<?, ?>;
        };
    }
}
