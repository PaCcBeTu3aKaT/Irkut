package иркут.локализация;

import иркут.рантайм.IrkutMetadata;
import java.text.NumberFormat;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Currency;
import java.util.Locale;
import java.util.Objects;

/**
 * Локализованное форматирование чисел, процентов, валют и дат.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.локализация")
public final class ФорматЛокали {
    private ФорматЛокали() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static Locale локаль(String язык) {
        return Locale.forLanguageTag(СловарьПереводов.normalizeLanguage(язык));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String число(double значение, String язык) {
        return NumberFormat.getNumberInstance(локаль(язык)).format(значение);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String процент(double доля, String язык) {
        return NumberFormat.getPercentInstance(локаль(язык)).format(доля);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String валюта(double сумма, String код_валюты, String язык) {
        Objects.requireNonNull(код_валюты, "код_валюты");
        NumberFormat nf = NumberFormat.getCurrencyInstance(локаль(язык));
        nf.setCurrency(Currency.getInstance(код_валюты.trim().toUpperCase(Locale.ROOT)));
        return nf.format(сумма);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String дата(long эпоха_мс, String язык) {
        DateTimeFormatter fmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(локаль(язык));
        return fmt.format(Instant.ofEpochMilli(эпоха_мс).atZone(ZoneId.systemDefault()));
    }
}
