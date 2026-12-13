package иркут.система;

import иркут.рантайм.IrkutMetadata;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Сведения об операционной системе, среде исполнения, каталогах и переменных окружения.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.система")
public final class СистемаОС {
    private СистемаОС() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static String имя() { return System.getProperty("os.name", ""); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static String архитектура() { return System.getProperty("os.arch", ""); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static String версия() { return System.getProperty("os.version", ""); }

    public static boolean windows() { return имя().toLowerCase(Locale.ROOT).contains("win"); }
    public static boolean linux() { return имя().toLowerCase(Locale.ROOT).contains("nux") || имя().toLowerCase(Locale.ROOT).contains("nix"); }
    public static boolean macos() { String n = имя().toLowerCase(Locale.ROOT); return n.contains("mac") || n.contains("darwin"); }

    public static int процессоров() { return Runtime.getRuntime().availableProcessors(); }
    public static long свободная_память() { return Runtime.getRuntime().freeMemory(); }
    public static long всего_памяти() { return Runtime.getRuntime().totalMemory(); }
    public static long максимум_памяти() { return Runtime.getRuntime().maxMemory(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static String имя_пользователя() { return System.getProperty("user.name", ""); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Path домашний_каталог() { return Path.of(System.getProperty("user.home", ".")).toAbsolutePath().normalize(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Path временный_каталог() { return Path.of(System.getProperty("java.io.tmpdir", ".")).toAbsolutePath().normalize(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Path рабочий_каталог() { return Path.of("").toAbsolutePath().normalize(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String переменная(String имя, String по_умолчанию) {
        Objects.requireNonNull(имя, "имя");
        Objects.requireNonNull(по_умолчанию, "по_умолчанию");
        String val = System.getenv(имя);
        return val != null ? val : по_умолчанию;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static Map<String, String> все_переменные() {
        return System.getenv();
    }
}
