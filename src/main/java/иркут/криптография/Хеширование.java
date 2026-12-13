package иркут.криптография;

import иркут.рантайм.IrkutMetadata;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;
import javax.crypto.Mac;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Криптографическое хеширование, HMAC-SHA256 и выработка ключей PBKDF2.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.криптография")
public final class Хеширование {
    private Хеширование() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static byte[] хеш(АлгоритмХеша алгоритм, byte[] данные) {
        Objects.requireNonNull(алгоритм, "алгоритм");
        Objects.requireNonNull(данные, "данные");
        try {
            return MessageDigest.getInstance(алгоритм.jca()).digest(данные);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Недоступен алгоритм хеширования: " + алгоритм, e);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String хеш_hex(АлгоритмХеша алгоритм, byte[] данные) {
        return HexFormat.of().formatHex(хеш(алгоритм, данные));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String хеш_текста(АлгоритмХеша алгоритм, String текст) {
        Objects.requireNonNull(текст, "текст");
        return хеш_hex(алгоритм, текст.getBytes(StandardCharsets.UTF_8));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static byte[] hmac_sha256(byte[] ключ, byte[] данные) {
        Objects.requireNonNull(ключ, "ключ");
        Objects.requireNonNull(данные, "данные");
        if (ключ.length == 0) {
            throw new IllegalArgumentException("Ключ HMAC не может быть пустым");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(ключ, "HmacSHA256"));
            return mac.doFinal(данные);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Ошибка вычисления HMAC-SHA256", e);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String hmac_sha256_hex(byte[] ключ, byte[] данные) {
        return HexFormat.of().formatHex(hmac_sha256(ключ, данные));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static boolean проверить_hmac(byte[] ключ, byte[] данные, byte[] подпись) {
        Objects.requireNonNull(подпись, "подпись");
        return MessageDigest.isEqual(hmac_sha256(ключ, данные), подпись);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static boolean безопасное_равенство(byte[] левый, byte[] правый) {
        Objects.requireNonNull(левый, "левый");
        Objects.requireNonNull(правый, "правый");
        return MessageDigest.isEqual(левый, правый);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static byte[] pbkdf2(String пароль, byte[] соль, int итерации, int биты_ключа) {
        Objects.requireNonNull(пароль, "пароль");
        Objects.requireNonNull(соль, "соль");
        if (итерации < 10_000) {
            throw new IllegalArgumentException("Рекомендуется не менее 10 000 итераций PBKDF2: " + итерации);
        }
        if (биты_ключа < 128 || биты_ключа % 8 != 0) {
            throw new IllegalArgumentException("Некорректная длина ключа в битах: " + биты_ключа);
        }
        char[] chars = пароль.toCharArray();
        PBEKeySpec spec = new PBEKeySpec(chars, соль, итерации, биты_ключа);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Ошибка PBKDF2", e);
        } finally {
            spec.clearPassword();
            java.util.Arrays.fill(chars, '\0');
        }
    }
}
