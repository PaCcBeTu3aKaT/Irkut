package иркут.безопасность;

import иркут.рантайм.IrkutMetadata;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/** Политики проверки имён файлов, защиты от Zip-Slip / архивных бомб и определения формата по сигнатуре. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.безопасность")
public final class ПолитикаФайлов {
    private static final Set<String> RESERVED_WINDOWS = Set.of(
            "CON", "PRN", "AUX", "NUL",
            "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
            "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9"
    );

    private ПолитикаФайлов() {}

    /** Проверяет допустимость одного сегмента имени файла (в том числе зарезервированных имён Windows и спецсимволов). */
    public static void проверить_сегмент_имени(String имя) {
        Objects.requireNonNull(имя, "имя");
        if (имя.isEmpty() || ".".equals(имя) || "..".equals(имя)) {
            throw new IllegalArgumentException("Недопустимый сегмент пути: " + имя);
        }
        if (имя.endsWith(" ") || имя.endsWith(".")) {
            throw new IllegalArgumentException("Имя файла не должно оканчиваться точкой или пробелом: " + имя);
        }
        for (int i = 0; i < имя.length(); i++) {
            char ch = имя.charAt(i);
            if (ch < 32 || "<>:\"/\\|?*".indexOf(ch) >= 0) {
                throw new IllegalArgumentException("Запрещённый символ в имени файла: " + имя);
            }
        }
        String base = имя;
        int dot = base.indexOf('.');
        if (dot >= 0) base = base.substring(0, dot);
        if (RESERVED_WINDOWS.contains(base.toUpperCase(Locale.ROOT))) {
            throw new IllegalArgumentException("Зарезервированное системное имя файла: " + имя);
        }
    }

    /** Безопасно разрешает запись архива относительно целевого каталога (защита от Zip-Slip). */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static Path проверить_запись_архива(Path каталог, String имяЗаписи) {
        Objects.requireNonNull(каталог, "каталог");
        Objects.requireNonNull(имяЗаписи, "имяЗаписи");
        if (имяЗаписи.indexOf('\0') >= 0) throw new SecurityException("Нулевой байт в записи архива");
        String normalized = имяЗаписи.replace('\\', '/');
        if (normalized.startsWith("/") || (normalized.length() >= 2 && normalized.charAt(1) == ':')) {
            throw new SecurityException("Абсолютный путь в записи архива запрещён: " + имяЗаписи);
        }
        String path = normalized.endsWith("/") ? normalized.substring(0, normalized.length() - 1) : normalized;
        for (String seg : path.split("/", -1)) проверить_сегмент_имени(seg);
        Path root = каталог.toAbsolutePath().normalize();
        Path target = root.resolve(normalized).normalize();
        if (!target.startsWith(root) || target.equals(root)) {
            throw new SecurityException("Попытка обхода каталога (Zip-Slip): " + имяЗаписи);
        }
        for (Path seg : root.relativize(target)) {
            проверить_сегмент_имени(seg.toString());
        }
        return target;
    }

    /** Проверяет распаковываемый объём на защиту от zip-бомбы. */
    public static void проверить_распаковку(long сжатыйРазмер, long распакованныйРазмер, int максКоэффициент, long максБайт) {
        if (сжатыйРазмер < 0 || распакованныйРазмер < 0 || максКоэффициент <= 0 || максБайт <= 0) {
            throw new IllegalArgumentException("Некорректные параметры лимита распаковки");
        }
        if (распакованныйРазмер > максБайт) {
            throw new SecurityException("Превышен максимальный размер распаковки: " + распакованныйРазмер + " > " + максБайт);
        }
        if (сжатыйРазмер == 0 && распакованныйРазмер > 0) {
            throw new SecurityException("Подозрительная степень сжатия при нулевом сжатом размере");
        }
        if (сжатыйРазмер > 0 && (распакованныйРазмер / сжатыйРазмер > максКоэффициент || (распакованныйРазмер / сжатыйРазмер == максКоэффициент && распакованныйРазмер % сжатыйРазмер != 0))) {
            throw new SecurityException("Превышен безопасный коэффициент сжатия (" + максКоэффициент + "x)");
        }
    }

    /** Определяет тип файла по магическим байтам заголовка, не доверяя расширению. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String определить_тип_по_сигнатуре(byte[] байты) {
        Objects.requireNonNull(байты, "байты");
        if (байты.length >= 8 && (байты[0] & 0xFF) == 0x89 && байты[1] == 'P' && байты[2] == 'N' && байты[3] == 'G') {
            return "image/png";
        }
        if (байты.length >= 3 && (байты[0] & 0xFF) == 0xFF && (байты[1] & 0xFF) == 0xD8 && (байты[2] & 0xFF) == 0xFF) {
            return "image/jpeg";
        }
        if (байты.length >= 6 && байты[0] == 'G' && байты[1] == 'I' && байты[2] == 'F' && байты[3] == '8'
                && (байты[4] == '7' || байты[4] == '9') && байты[5] == 'a') {
            return "image/gif";
        }
        if (байты.length >= 4 && байты[0] == '%' && байты[1] == 'P' && байты[2] == 'D' && байты[3] == 'F') {
            return "application/pdf";
        }
        if (байты.length >= 4 && байты[0] == 'P' && байты[1] == 'K' && байты[2] == 3 && байты[3] == 4) {
            return "application/zip";
        }
        if (байты.length >= 2 && (байты[0] & 0xFF) == 0x1F && (байты[1] & 0xFF) == 0x8B) {
            return "application/gzip";
        }
        if (байты.length >= 10 && new String(байты, 0, 10, java.nio.charset.StandardCharsets.US_ASCII).startsWith("#?RADIANCE")) {
            return "image/vnd.radiance";
        }
        return "application/octet-stream";
    }
}
