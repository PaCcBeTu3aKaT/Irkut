package иркут.сеть;

import иркут.рантайм.IrkutMetadata;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Принятая UDP-дейтаграмма с полезной нагрузкой и адресом отправителя.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.сеть")
public final class ПакетUdp {
    private final byte[] data;
    private final АдресСети sender;

    ПакетUdp(byte[] data, АдресСети sender) {
        this.data = Objects.requireNonNull(data);
        this.sender = Objects.requireNonNull(sender);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public byte[] данные() { return data.clone(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String текст() { return new String(data, StandardCharsets.UTF_8); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public АдресСети отправитель() { return sender; }
}
