package иркут.криптография;

import иркут.рантайм.IrkutMetadata;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.Objects;

/**
 * Асимметричная электронная цифровая подпись на базе Ed25519.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.криптография")
public final class ЦифроваяПодпись {
    private ЦифроваяПодпись() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ПараКлючей создать_ключи() {
        try {
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("Ed25519");
            KeyPair kp = kpg.generateKeyPair();
            return new ПараКлючей(kp.getPublic().getEncoded(), kp.getPrivate().getEncoded());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Алгоритм Ed25519 недоступен", e);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static byte[] подписать(byte[] закрытый_ключ, byte[] данные) {
        Objects.requireNonNull(закрытый_ключ, "закрытый_ключ");
        Objects.requireNonNull(данные, "данные");
        try {
            PrivateKey priv = KeyFactory.getInstance("Ed25519").generatePrivate(new PKCS8EncodedKeySpec(закрытый_ключ));
            Signature sig = Signature.getInstance("Ed25519");
            sig.initSign(priv);
            sig.update(данные);
            return sig.sign();
        } catch (GeneralSecurityException e) {
            throw new IllegalArgumentException("Ошибка подписи данных Ed25519", e);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static byte[] подписать_текст(byte[] закрытый_ключ, String текст) {
        Objects.requireNonNull(текст, "текст");
        return подписать(закрытый_ключ, текст.getBytes(StandardCharsets.UTF_8));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static boolean проверить(byte[] открытый_ключ, byte[] данные, byte[] подпись) {
        Objects.requireNonNull(открытый_ключ, "открытый_ключ");
        Objects.requireNonNull(данные, "данные");
        Objects.requireNonNull(подпись, "подпись");
        try {
            PublicKey pub = KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(открытый_ключ));
            Signature sig = Signature.getInstance("Ed25519");
            sig.initVerify(pub);
            sig.update(данные);
            return sig.verify(подпись);
        } catch (GeneralSecurityException e) {
            return false;
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static boolean проверить_текст(byte[] открытый_ключ, String текст, byte[] подпись) {
        Objects.requireNonNull(текст, "текст");
        return проверить(открытый_ключ, текст.getBytes(StandardCharsets.UTF_8), подпись);
    }
}
