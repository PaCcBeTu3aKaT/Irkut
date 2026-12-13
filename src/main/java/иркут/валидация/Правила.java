package иркут.валидация;

import иркут.рантайм.IrkutMetadata;
import java.net.URI;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Набор типовых правил проверки строк, чисел, коллекций и пользовательских предикатов.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.валидация")
public final class Правила {
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private Правила() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static <T> ПравилоПроверки<T> обязательно() {
        return (поле, значение, ошибки) -> {
            if (значение == null) {
                ошибки.add(new ОшибкаВалидации(поле, "обязательно", "значение обязательно"));
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static <T> ПравилоПроверки<T> одно_из(Collection<? extends T> допустимые) {
        Objects.requireNonNull(допустимые, "допустимые");
        List<T> copy = List.copyOf(допустимые);
        return (поле, значение, ошибки) -> {
            if (значение == null || !copy.contains(значение)) {
                ошибки.add(new ОшибкаВалидации(поле, "допустимые", "значение должно входить в допустимый список"));
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static <T> ПравилоПроверки<T> условие(Predicate<? super T> тест, String код, String сообщение) {
        Objects.requireNonNull(тест, "тест");
        Objects.requireNonNull(код, "код");
        Objects.requireNonNull(сообщение, "сообщение");
        return (поле, значение, ошибки) -> {
            if (значение == null || !тест.test(значение)) {
                ошибки.add(new ОшибкаВалидации(поле, код, сообщение));
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПравилоПроверки<String> не_пустая() {
        return (поле, значение, ошибки) -> {
            if (значение == null || значение.isEmpty()) {
                ошибки.add(new ОшибкаВалидации(поле, "не_пустая", "строка не должна быть пустой"));
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПравилоПроверки<String> не_пробельная() {
        return (поле, значение, ошибки) -> {
            if (значение == null || значение.isBlank()) {
                ошибки.add(new ОшибкаВалидации(поле, "не_пробельная", "строка не должна быть пустой или состоять из пробелов"));
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПравилоПроверки<String> мин_длина(int минимум) {
        if (минимум < 0) throw new IllegalArgumentException("Минимальная длина >= 0");
        return (поле, значение, ошибки) -> {
            if (значение == null || значение.length() < минимум) {
                ошибки.add(new ОшибкаВалидации(поле, "мин_длина", "длина должна быть не менее " + минимум));
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПравилоПроверки<String> макс_длина(int максимум) {
        if (максимум < 0) throw new IllegalArgumentException("Максимальная длина >= 0");
        return (поле, значение, ошибки) -> {
            if (значение != null && значение.length() > максимум) {
                ошибки.add(new ОшибкаВалидации(поле, "макс_длина", "длина не должна превышать " + максимум));
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПравилоПроверки<String> длина_между(int минимум, int максимум) {
        if (минимум < 0 || максимум < минимум) throw new IllegalArgumentException("Некорректный диапазон длины");
        return (поле, значение, ошибки) -> {
            if (значение == null || значение.length() < минимум || значение.length() > максимум) {
                ошибки.add(new ОшибкаВалидации(поле, "длина_между", "длина должна быть от " + минимум + " до " + максимум));
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ПравилоПроверки<String> шаблон(String регулярка, String сообщение) {
        Pattern compiled = Pattern.compile(Objects.requireNonNull(регулярка, "регулярка"));
        Objects.requireNonNull(сообщение, "сообщение");
        return (поле, значение, ошибки) -> {
            if (значение == null || !compiled.matcher(значение).matches()) {
                ошибки.add(new ОшибкаВалидации(поле, "шаблон", сообщение));
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПравилоПроверки<String> эл_почта() {
        return (поле, значение, ошибки) -> {
            if (значение == null || !EMAIL_PATTERN.matcher(значение).matches()) {
                ошибки.add(new ОшибкаВалидации(поле, "эл_почта", "некорректный адрес электронной почты"));
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПравилоПроверки<String> веб_адрес() {
        return (поле, значение, ошибки) -> {
            if (значение == null || значение.isBlank()) {
                ошибки.add(new ОшибкаВалидации(поле, "веб_адрес", "некорректный веб-адрес"));
                return;
            }
            try {
                URI uri = URI.create(значение);
                String scheme = uri.getScheme();
                if ((!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) || uri.getHost() == null) {
                    ошибки.add(new ОшибкаВалидации(поле, "веб_адрес", "требуется http/https адрес с хостом"));
                }
            } catch (IllegalArgumentException bad) {
                ошибки.add(new ОшибкаВалидации(поле, "веб_адрес", "некорректный веб-адрес"));
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПравилоПроверки<String> код_ууид() {
        return (поле, значение, ошибки) -> {
            if (значение == null) {
                ошибки.add(new ОшибкаВалидации(поле, "код_ууид", "ожидается корректный UUID"));
                return;
            }
            try {
                UUID.fromString(значение);
            } catch (IllegalArgumentException bad) {
                ошибки.add(new ОшибкаВалидации(поле, "код_ууид", "ожидается корректный UUID"));
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПравилоПроверки<Number> целое_между(long минимум, long максимум) {
        if (максимум < минимум) throw new IllegalArgumentException("Некорректный диапазон");
        return (поле, значение, ошибки) -> {
            if (значение == null || значение.longValue() < минимум || значение.longValue() > максимум) {
                ошибки.add(new ОшибкаВалидации(поле, "целое_между", "значение должно быть от " + минимум + " до " + максимум));
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПравилоПроверки<Number> число_между(double минимум, double максимум) {
        if (!Double.isFinite(минимум) || !Double.isFinite(максимум) || максимум < минимум) {
            throw new IllegalArgumentException("Некорректный числовой диапазон");
        }
        return (поле, значение, ошибки) -> {
            if (значение == null || !Double.isFinite(значение.doubleValue())
                    || значение.doubleValue() < минимум || значение.doubleValue() > максимум) {
                ошибки.add(new ОшибкаВалидации(поле, "число_между", "значение должно быть от " + минимум + " до " + максимум));
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПравилоПроверки<Number> положительное() {
        return (поле, значение, ошибки) -> {
            if (значение == null || !Double.isFinite(значение.doubleValue()) || значение.doubleValue() <= 0.0) {
                ошибки.add(new ОшибкаВалидации(поле, "положительное", "значение должно быть > 0"));
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПравилоПроверки<Number> неотрицательное() {
        return (поле, значение, ошибки) -> {
            if (значение == null || !Double.isFinite(значение.doubleValue()) || значение.doubleValue() < 0.0) {
                ошибки.add(new ОшибкаВалидации(поле, "неотрицательное", "значение должно быть >= 0"));
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static <E> ПравилоПроверки<Collection<E>> не_пустой_список() {
        return (поле, значение, ошибки) -> {
            if (значение == null || значение.isEmpty()) {
                ошибки.add(new ОшибкаВалидации(поле, "не_пустой_список", "список не должен быть пустым"));
            }
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static <E> ПравилоПроверки<Collection<E>> размер_списка(int минимум, int максимум) {
        if (минимум < 0 || максимум < минимум) throw new IllegalArgumentException("Некорректный диапазон размера");
        return (поле, значение, ошибки) -> {
            if (значение == null || значение.size() < минимум || значение.size() > максимум) {
                ошибки.add(new ОшибкаВалидации(поле, "размер_списка", "размер списка должен быть от " + минимум + " до " + максимум));
            }
        };
    }
}
