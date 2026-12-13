package иркут.локализация;

import иркут.рантайм.IrkutMetadata;
import java.util.Locale;
import java.util.Objects;

/**
 * Выбор грамматической формы множественного числа для языка (включая славянские правила).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.локализация")
public final class ПравилаЧисла {
    private ПравилаЧисла() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static КатегорияЧисла выбрать(String язык, long число) {
        Objects.requireNonNull(язык, "язык");
        String base = baseLanguage(язык);
        long n = Math.abs(число);
        return switch (base) {
            case "ru", "uk", "be" -> slavic(n);
            case "pl" -> polish(n);
            case "en", "de", "es", "it", "pt", "nl" -> n == 1 ? КатегорияЧисла.ОДИН : КатегорияЧисла.ДРУГОЕ;
            case "fr" -> (n == 0 || n == 1) ? КатегорияЧисла.ОДИН : КатегорияЧисла.ДРУГОЕ;
            case "ja", "zh", "ko", "tr" -> КатегорияЧисла.ДРУГОЕ;
            default -> n == 1 ? КатегорияЧисла.ОДИН : КатегорияЧисла.ДРУГОЕ;
        };
    }

    static String baseLanguage(String tag) {
        String clean = tag.trim().replace('_', '-').toLowerCase(Locale.ROOT);
        int dash = clean.indexOf('-');
        return dash > 0 ? clean.substring(0, dash) : clean;
    }

    private static КатегорияЧисла slavic(long n) {
        long mod10 = n % 10;
        long mod100 = n % 100;
        if (mod10 == 1 && mod100 != 11) {
            return КатегорияЧисла.ОДИН;
        }
        if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) {
            return КатегорияЧисла.НЕСКОЛЬКО;
        }
        return КатегорияЧисла.МНОГО;
    }

    private static КатегорияЧисла polish(long n) {
        if (n == 1) return КатегорияЧисла.ОДИН;
        long mod10 = n % 10;
        long mod100 = n % 100;
        if (mod10 >= 2 && mod10 <= 4 && (mod100 < 12 || mod100 > 14)) {
            return КатегорияЧисла.НЕСКОЛЬКО;
        }
        return КатегорияЧисла.МНОГО;
    }
}
