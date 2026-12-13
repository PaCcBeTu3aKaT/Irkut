package иркут.сеть;

import иркут.рантайм.IrkutMetadata;
import java.net.InetSocketAddress;
import java.util.Objects;

/**
 * Сетевой адрес из имени узла и номера порта (0..65535).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.сеть")
public final class АдресСети {
    private final String host;
    private final int port;

    public АдресСети(String хост, int порт) {
        this.host = Objects.requireNonNull(хост, "хост").trim();
        if (this.host.isEmpty()) {
            throw new IllegalArgumentException("Пустое имя узла");
        }
        if (порт < 0 || порт > 65535) {
            throw new IllegalArgumentException("Порт вне диапазона 0..65535: " + порт);
        }
        this.port = порт;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static АдресСети создать(String хост, int порт) {
        return new АдресСети(хост, порт);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static АдресСети локальный(int порт) {
        return new АдресСети("127.0.0.1", порт);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String хост() { return host; }

    public int порт() { return port; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public InetSocketAddress в_адрес_сокет() {
        return new InetSocketAddress(host, port);
    }

    @Override
    public boolean equals(Object obj) {
        return obj instanceof АдресСети other && port == other.port && host.equals(other.host);
    }

    @Override
    public int hashCode() {
        return 31 * host.hashCode() + port;
    }

    @Override
    public String toString() {
        return host + ":" + port;
    }
}
