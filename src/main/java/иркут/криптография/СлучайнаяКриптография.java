package иркут.криптография;

import иркут.рантайм.IrkutMetadata;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Криптографически стойкий генератор случайных байтов, токенов и UUID.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.криптография")
public final class СлучайнаяКриптография {
    private static final SecureRandom RNG = new SecureRandom();

    private СлучайнаяКриптография() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static byte[] байты(int длина) {
        if (длина < 0) {
            throw new IllegalArgumentException("Длина не может быть отрицательной: " + длина);
        }
        byte[] out = new byte[длина];
        RNG.nextBytes(out);
        return out;
    }

    public static int целое(int граница) {
        if (граница <= 0) {
            throw new IllegalArgumentException("Граница должна быть > 0: " + граница);
        }
        return RNG.nextInt(граница);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static String токен_hex(int байт) {
        return HexFormat.of().formatHex(байты(байт));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static String токен_base64(int байт) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(байты(байт));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static String uuid() {
        return UUID.randomUUID().toString();
    }
}
