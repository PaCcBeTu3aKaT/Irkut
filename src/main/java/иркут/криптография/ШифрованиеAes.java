package иркут.криптография;

import иркут.рантайм.IrkutMetadata;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Objects;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Аутентифицированное симметричное шифрование AES-GCM (256-битный ключ, 12-байтный IV, 128-битный тег).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.криптография")
public final class ШифрованиеAes {
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private ШифрованиеAes() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static byte[] сгенерировать_ключ() {
        return СлучайнаяКриптография.байты(32);
    }

    private static void validateKey(byte[] key) {
        Objects.requireNonNull(key, "ключ");
        if (key.length != 16 && key.length != 24 && key.length != 32) {
            throw new IllegalArgumentException("Длина ключа AES должна быть 16, 24 или 32 байта: " + key.length);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static byte[] зашифровать(byte[] ключ, byte[] данные) {
        validateKey(ключ);
        Objects.requireNonNull(данные, "данные");
        byte[] iv = СлучайнаяКриптография.байты(IV_BYTES);
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(ключ, "AES"), new GCMParameterSpec(TAG_BITS, iv));
            byte[] encrypted = cipher.doFinal(данные);
            byte[] out = new byte[IV_BYTES + encrypted.length];
            System.arraycopy(iv, 0, out, 0, IV_BYTES);
            System.arraycopy(encrypted, 0, out, IV_BYTES, encrypted.length);
            return out;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Ошибка шифрования AES-GCM", e);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static byte[] расшифровать(byte[] ключ, byte[] шифротекст) {
        validateKey(ключ);
        Objects.requireNonNull(шифротекст, "шифротекст");
        if (шифротекст.length < IV_BYTES + 16) {
            throw new IllegalArgumentException("Повреждённый или слишком короткий шифротекст");
        }
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(ключ, "AES"), new GCMParameterSpec(TAG_BITS, шифротекст, 0, IV_BYTES));
            return cipher.doFinal(шифротекст, IV_BYTES, шифротекст.length - IV_BYTES);
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Не удалось расшифровать данные (неверный ключ или повреждённый шифротекст)", e);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static byte[] зашифровать_текст(byte[] ключ, String текст) {
        Objects.requireNonNull(текст, "текст");
        return зашифровать(ключ, текст.getBytes(StandardCharsets.UTF_8));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String расшифровать_текст(byte[] ключ, byte[] шифротекст) {
        return new String(расшифровать(ключ, шифротекст), StandardCharsets.UTF_8);
    }
}
