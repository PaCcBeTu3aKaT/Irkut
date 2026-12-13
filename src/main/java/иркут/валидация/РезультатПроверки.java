package иркут.валидация;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Неизменяемый итог проверки объекта или схемы данных.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.валидация")
public final class РезультатПроверки {
    private static final РезультатПроверки OK = new РезультатПроверки(List.of());

    private final List<ОшибкаВалидации> errors;

    private РезультатПроверки(List<ОшибкаВалидации> errors) {
        this.errors = List.copyOf(errors);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static РезультатПроверки успех() {
        return OK;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static РезультатПроверки с_ошибкой(String поле, String код, String сообщение) {
        return new РезультатПроверки(List.of(new ОшибкаВалидации(поле, код, сообщение)));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static РезультатПроверки из_ошибок(List<ОшибкаВалидации> ошибки) {
        Objects.requireNonNull(ошибки, "ошибки");
        if (ошибки.isEmpty()) {
            return OK;
        }
        for (ОшибкаВалидации err : ошибки) {
            Objects.requireNonNull(err, "ошибка");
        }
        return new РезультатПроверки(ошибки);
    }

    public boolean валиден() {
        return errors.isEmpty();
    }

    public boolean есть_ошибки() {
        return !errors.isEmpty();
    }

    public int количество_ошибок() {
        return errors.size();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<ОшибкаВалидации> ошибки() {
        return errors;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public List<ОшибкаВалидации> по_полю(String поле) {
        Objects.requireNonNull(поле, "поле");
        List<ОшибкаВалидации> found = new ArrayList<>();
        for (ОшибкаВалидации e : errors) {
            if (e.поле().equals(поле)) {
                found.add(e);
            }
        }
        return List.copyOf(found);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Optional<ОшибкаВалидации> первая_ошибка() {
        return errors.isEmpty() ? Optional.empty() : Optional.of(errors.get(0));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<String> сообщения() {
        List<String> out = new ArrayList<>(errors.size());
        for (ОшибкаВалидации e : errors) {
            out.add(e.форматировать());
        }
        return List.copyOf(out);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public РезультатПроверки объединить(РезультатПроверки другой) {
        Objects.requireNonNull(другой, "другой");
        if (errors.isEmpty()) return другой;
        if (другой.errors.isEmpty()) return this;
        List<ОшибкаВалидации> combined = new ArrayList<>(errors.size() + другой.errors.size());
        combined.addAll(errors);
        combined.addAll(другой.errors);
        return new РезультатПроверки(combined);
    }

    public void выбросить_при_ошибке() {
        if (!errors.isEmpty()) {
            throw new IllegalArgumentException(String.join("; ", сообщения()));
        }
    }
}
