package иркут.валидация;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Построитель правил проверки для произвольных объектов с поддержкой вложенных валидаторов.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.валидация")
public final class Валидатор<T> {
    @FunctionalInterface
    private interface Шаг<T> {
        void применить(T цель, List<ОшибкаВалидации> ошибки);
    }

    private final List<Шаг<T>> steps = new ArrayList<>();

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static <T> Валидатор<T> создать() {
        return new Валидатор<>();
    }

    @SafeVarargs
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public final <V> Валидатор<T> поле(
            String имя,
            Function<? super T, ? extends V> экстрактор,
            ПравилоПроверки<? super V>... правила) {
        Objects.requireNonNull(имя, "имя");
        Objects.requireNonNull(экстрактор, "экстрактор");
        Objects.requireNonNull(правила, "правила");
        List<ПравилоПроверки<? super V>> list = List.of(правила);
        steps.add((цель, ошибки) -> {
            V val = экстрактор.apply(цель);
            for (ПравилоПроверки<? super V> rule : list) {
                rule.проверить(имя, val, ошибки);
            }
        });
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public <V> Валидатор<T> вложенный(
            String имя,
            Function<? super T, ? extends V> экстрактор,
            Валидатор<V> вложенный) {
        Objects.requireNonNull(имя, "имя");
        Objects.requireNonNull(экстрактор, "экстрактор");
        Objects.requireNonNull(вложенный, "вложенный");
        steps.add((цель, ошибки) -> {
            V child = экстрактор.apply(цель);
            if (child == null) {
                ошибки.add(new ОшибкаВалидации(имя, "обязательно", "вложенный объект обязателен"));
                return;
            }
            РезультатПроверки sub = вложенный.проверить(child);
            for (ОшибкаВалидации err : sub.ошибки()) {
                String path = err.поле().isEmpty() || "*".equals(err.поле())
                        ? имя
                        : имя + "." + err.поле();
                ошибки.add(new ОшибкаВалидации(path, err.код(), err.сообщение()));
            }
        });
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Валидатор<T> общее_правило(Predicate<? super T> условие, String код, String сообщение) {
        Objects.requireNonNull(условие, "условие");
        Objects.requireNonNull(код, "код");
        Objects.requireNonNull(сообщение, "сообщение");
        steps.add((цель, ошибки) -> {
            if (!условие.test(цель)) {
                ошибки.add(new ОшибкаВалидации("*", код, сообщение));
            }
        });
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public РезультатПроверки проверить(T объект) {
        if (объект == null) {
            return РезультатПроверки.с_ошибкой("*", "обязательно", "объект проверки отсутствует");
        }
        List<ОшибкаВалидации> errors = new ArrayList<>();
        for (Шаг<T> step : steps) {
            step.применить(объект, errors);
        }
        return РезультатПроверки.из_ошибок(errors);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public T проверить_и_выбросить(T объект) {
        проверить(объект).выбросить_при_ошибке();
        return объект;
    }
}
