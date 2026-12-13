package иркут.валидация;

import иркут.данные.УзелДанных;
import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Декларативная схема валидации структур {@link УзелДанных} (JSON и конфигурации).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.валидация")
public final class СхемаДанных {
    private interface ПроверкаПоля {
        void выполнить(УзелДанных родитель, List<ОшибкаВалидации> ошибки);
    }

    private final List<ПроверкаПоля> checks = new ArrayList<>();
    private final Set<String> knownKeys = new LinkedHashSet<>();
    private boolean disallowExtra;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static СхемаДанных создать() {
        return new СхемаДанных();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public СхемаДанных запретить_лишние_поля(boolean значение) {
        this.disallowExtra = значение;
        return this;
    }

    @SafeVarargs
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public final СхемаДанных строка(String имя, boolean обязательно, ПравилоПроверки<? super String>... правила) {
        Objects.requireNonNull(имя, "имя");
        Objects.requireNonNull(правила, "правила");
        knownKeys.add(имя);
        List<ПравилоПроверки<? super String>> list = List.of(правила);
        checks.add((obj, errs) -> {
            УзелДанных v = obj.найти(имя);
            if (v == null || v.пусто_ли()) {
                if (обязательно) errs.add(new ОшибкаВалидации(имя, "обязательно", "поле обязательно"));
                return;
            }
            if (!v.строка_ли()) {
                errs.add(new ОшибкаВалидации(имя, "тип", "ожидалась строка"));
                return;
            }
            String s = v.строка();
            for (ПравилоПроверки<? super String> r : list) {
                r.проверить(имя, s, errs);
            }
        });
        return this;
    }

    @SafeVarargs
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public final СхемаДанных число(String имя, boolean обязательно, ПравилоПроверки<? super Number>... правила) {
        Objects.requireNonNull(имя, "имя");
        Objects.requireNonNull(правила, "правила");
        knownKeys.add(имя);
        List<ПравилоПроверки<? super Number>> list = List.of(правила);
        checks.add((obj, errs) -> {
            УзелДанных v = obj.найти(имя);
            if (v == null || v.пусто_ли()) {
                if (обязательно) errs.add(new ОшибкаВалидации(имя, "обязательно", "поле обязательно"));
                return;
            }
            if (!v.число_ли()) {
                errs.add(new ОшибкаВалидации(имя, "тип", "ожидалось число"));
                return;
            }
            Number num = v.целое_ли() ? v.целое() : v.дробное();
            for (ПравилоПроверки<? super Number> r : list) {
                r.проверить(имя, num, errs);
            }
        });
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public СхемаДанных логическое(String имя, boolean обязательно) {
        Objects.requireNonNull(имя, "имя");
        knownKeys.add(имя);
        checks.add((obj, errs) -> {
            УзелДанных v = obj.найти(имя);
            if (v == null || v.пусто_ли()) {
                if (обязательно) errs.add(new ОшибкаВалидации(имя, "обязательно", "поле обязательно"));
                return;
            }
            if (!v.логическое_ли()) {
                errs.add(new ОшибкаВалидации(имя, "тип", "ожидалось логическое значение"));
            }
        });
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public СхемаДанных вложенный(String имя, boolean обязательно, СхемаДанных подсхема) {
        Objects.requireNonNull(имя, "имя");
        Objects.requireNonNull(подсхема, "подсхема");
        knownKeys.add(имя);
        checks.add((obj, errs) -> {
            УзелДанных v = obj.найти(имя);
            if (v == null || v.пусто_ли()) {
                if (обязательно) errs.add(new ОшибкаВалидации(имя, "обязательно", "вложенный объект обязателен"));
                return;
            }
            РезультатПроверки sub = подсхема.проверить(v);
            for (ОшибкаВалидации e : sub.ошибки()) {
                String p = "*".equals(e.поле()) ? имя : имя + "." + e.поле();
                errs.add(new ОшибкаВалидации(p, e.код(), e.сообщение()));
            }
        });
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public СхемаДанных массив(String имя, boolean обязательно, int мин_элементов, int макс_элементов, СхемаДанных элемент_схема) {
        Objects.requireNonNull(имя, "имя");
        if (мин_элементов < 0 || макс_элементов < мин_элементов) {
            throw new IllegalArgumentException("Некорректный диапазон размера массива");
        }
        knownKeys.add(имя);
        checks.add((obj, errs) -> {
            УзелДанных v = obj.найти(имя);
            if (v == null || v.пусто_ли()) {
                if (обязательно) errs.add(new ОшибкаВалидации(имя, "обязательно", "массив обязателен"));
                return;
            }
            if (!v.массив_ли()) {
                errs.add(new ОшибкаВалидации(имя, "тип", "ожидался массив"));
                return;
            }
            List<УзелДанных> items = v.элементы();
            if (items.size() < мин_элементов || items.size() > макс_элементов) {
                errs.add(new ОшибкаВалидации(имя, "размер_массива", "число элементов должно быть от " + мин_элементов + " до " + макс_элементов));
            }
            if (элемент_схема != null) {
                for (int i = 0; i < items.size(); i++) {
                    РезультатПроверки sub = элемент_схема.проверить(items.get(i));
                    String prefix = имя + "[" + i + "]";
                    for (ОшибкаВалидации e : sub.ошибки()) {
                        String p = "*".equals(e.поле()) ? prefix : prefix + "." + e.поле();
                        errs.add(new ОшибкаВалидации(p, e.код(), e.сообщение()));
                    }
                }
            }
        });
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public СхемаДанных массив(String имя, boolean обязательно, int мин_элементов, int макс_элементов) {
        return массив(имя, обязательно, мин_элементов, макс_элементов, null);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public СхемаДанных пользовательское(String имя, boolean обязательно, Consumer<УзелДанных> проверка) {
        Objects.requireNonNull(имя, "имя");
        Objects.requireNonNull(проверка, "проверка");
        knownKeys.add(имя);
        checks.add((obj, errs) -> {
            УзелДанных v = obj.найти(имя);
            if (v == null || v.пусто_ли()) {
                if (обязательно) errs.add(new ОшибкаВалидации(имя, "обязательно", "поле обязательно"));
                return;
            }
            try {
                проверка.accept(v);
            } catch (RuntimeException err) {
                errs.add(new ОшибкаВалидации(имя, "правило", err.getMessage() != null ? err.getMessage() : "некорректное значение"));
            }
        });
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public РезультатПроверки проверить(УзелДанных узел) {
        if (узел == null || !узел.объект_ли()) {
            return РезультатПроверки.с_ошибкой("*", "тип", "ожидался JSON-объект");
        }
        List<ОшибкаВалидации> errors = new ArrayList<>();
        for (ПроверкаПоля c : checks) {
            c.выполнить(узел, errors);
        }
        if (disallowExtra) {
            for (String key : узел.ключи()) {
                if (!knownKeys.contains(key)) {
                    errors.add(new ОшибкаВалидации(key, "лишнее_поле", "неизвестное поле: " + key));
                }
            }
        }
        return РезультатПроверки.из_ошибок(errors);
    }
}
