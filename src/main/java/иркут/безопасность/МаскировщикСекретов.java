package иркут.безопасность;

import иркут.рантайм.IrkutMetadata;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/** Утилиты редактирования секретов перед записью в журналы, отчёты об ошибках и диагностические ответы. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.безопасность")
public final class МаскировщикСекретов {
    private static final String MASK = "***";
    private static final Pattern BEARER = Pattern.compile("(?i)\\b(Bearer|Basic)\\s+[A-Za-z0-9._~+/=-]+");
    private static final Pattern QUERY_SECRET = Pattern.compile(
            "(?i)([?&](?:token|access_token|api_key|apikey|secret|password|passwd|key|auth)=)([^&#\\s]+)");
    private static final Pattern JSON_SECRET = Pattern.compile(
            "(?i)(\"(?:password|passwd|secret|token|apiKey|api_key|authorization|privateKey|пароль|токен|секрет|ключ)\"\\s*:\\s*\")([^\"]*)(\")");
    private static final Set<String> SENSITIVE_KEYS = Set.of(
            "password", "passwd", "secret", "token", "access_token", "api_key", "apikey",
            "authorization", "cookie", "set-cookie", "x-api-key", "пароль", "токен", "секрет", "ключ");

    private МаскировщикСекретов() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String маскировать_текст(String текст) {
        Objects.requireNonNull(текст, "текст");
        String s = BEARER.matcher(текст).replaceAll("$1 " + MASK);
        s = QUERY_SECRET.matcher(s).replaceAll("$1" + MASK);
        s = JSON_SECRET.matcher(s).replaceAll("$1" + MASK + "$3");
        return s;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String маскировать_значение(String ключ, String значение) {
        Objects.requireNonNull(ключ, "ключ");
        Objects.requireNonNull(значение, "значение");
        String low = ключ.strip().toLowerCase(Locale.ROOT);
        if (SENSITIVE_KEYS.contains(low) || low.contains("secret") || low.contains("token")
                || low.contains("password") || low.contains("пароль") || low.contains("токен")) {
            return значение.isEmpty() ? "" : MASK;
        }
        return маскировать_текст(значение);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String скрыть_середину(String значение, int видимыеКрая) {
        Objects.requireNonNull(значение, "значение");
        if (видимыеКрая < 0) throw new IllegalArgumentException("Число видимых символов >= 0");
        if (значение.length() <= видимыеКрая * 2 + 1) return MASK;
        if (видимыеКрая == 0) return MASK;
        return значение.substring(0, видимыеКрая) + "..." + значение.substring(значение.length() - видимыеКрая);
    }
}
