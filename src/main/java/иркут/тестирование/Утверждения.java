package иркут.тестирование;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Набор утверждений для автоматического тестирования кода на Иркуте и Java.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.тестирование")
public final class Утверждения {
    private Утверждения() {}

    public static void истина(boolean условие, String сообщение) {
        if (!условие) {
            throw new AssertionError(сообщение != null && !сообщение.isBlank() ? сообщение : "Ожидалось истина");
        }
    }

    public static void истина(boolean условие) {
        истина(условие, "Ожидалось истина");
    }

    public static void ложь(boolean условие, String сообщение) {
        if (условие) {
            throw new AssertionError(сообщение != null && !сообщение.isBlank() ? сообщение : "Ожидалось ложь");
        }
    }

    public static void ложь(boolean условие) {
        ложь(условие, "Ожидалось ложь");
    }

    public static void равно(Object ожидаемое, Object фактическое) {
        if (!Objects.equals(ожидаемое, фактическое)) {
            throw new AssertionError("Ожидалось [" + ожидаемое + "], но получено [" + фактическое + "]");
        }
    }

    public static void не_равно(Object не_ожидаемое, Object фактическое) {
        if (Objects.equals(не_ожидаемое, фактическое)) {
            throw new AssertionError("Значения не должны совпадать: [" + фактическое + "]");
        }
    }

    public static void рядом(double ожидаемое, double фактическое, double допуск) {
        if (!Double.isFinite(допуск) || допуск < 0) {
            throw new IllegalArgumentException("Некорректный допуск: " + допуск);
        }
        if (!Double.isFinite(фактическое) || Math.abs(ожидаемое - фактическое) > допуск) {
            throw new AssertionError("Ожидалось " + ожидаемое + " ± " + допуск + ", получено " + фактическое);
        }
    }

    public static void пусто(Object значение) {
        if (значение != null) {
            throw new AssertionError("Ожидалось пусто (null), но получено: " + значение);
        }
    }

    public static void не_пусто(Object значение) {
        if (значение == null) {
            throw new AssertionError("Ожидалось непустое значение");
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static void содержит(String текст, String подстрока) {
        Objects.requireNonNull(текст, "текст");
        Objects.requireNonNull(подстрока, "подстрока");
        if (!текст.contains(подстрока)) {
            throw new AssertionError("Строка '" + текст + "' не содержит '" + подстрока + "'");
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static <T extends Throwable> T выбрасывает(Class<T> тип_исключения, Runnable действие) {
        Objects.requireNonNull(тип_исключения, "тип_исключения");
        Objects.requireNonNull(действие, "действие");
        try {
            действие.run();
        } catch (Throwable err) {
            if (тип_исключения.isInstance(err)) {
                return тип_исключения.cast(err);
            }
            throw new AssertionError("Ожидалось исключение " + тип_исключения.getSimpleName() + ", но получено " + err.getClass().getSimpleName(), err);
        }
        throw new AssertionError("Ожидалось исключение " + тип_исключения.getSimpleName() + ", но исключение не возникло");
    }

    public static void провалить(String сообщение) {
        throw new AssertionError(сообщение != null ? сообщение : "Тест провален");
    }
}
