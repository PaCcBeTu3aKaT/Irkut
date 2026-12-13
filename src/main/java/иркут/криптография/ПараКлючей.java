package иркут.криптография;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Пара асимметричных ключей (открытый X.509 и закрытый PKCS#8) для {@link ЦифроваяПодпись}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.криптография")
public final class ПараКлючей {
    private final byte[] publicKey;
    private final byte[] privateKey;

    ПараКлючей(byte[] publicKey, byte[] privateKey) {
        this.publicKey = Objects.requireNonNull(publicKey).clone();
        this.privateKey = Objects.requireNonNull(privateKey).clone();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public byte[] открытый() { return publicKey.clone(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public byte[] закрытый() { return privateKey.clone(); }
}
