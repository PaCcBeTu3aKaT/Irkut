package иркут.сеть;

import иркут.рантайм.IrkutMetadata;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Сокет обмена UDP-дейтаграммами.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.сеть")
public final class СокетUdp implements AutoCloseable {
    private final DatagramSocket socket;

    private СокетUdp(DatagramSocket socket) {
        this.socket = socket;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static СокетUdp открыть(int порт) throws IOException {
        return открыть("127.0.0.1", порт);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static СокетUdp открыть(String хост, int порт) throws IOException {
        АдресСети addr = new АдресСети(хост, порт);
        return new СокетUdp(new DatagramSocket(addr.порт(), InetAddress.getByName(addr.хост())));
    }

    public int локальный_порт() { return socket.getLocalPort(); }

    public void таймаут(int миллисекунд) throws IOException {
        if (миллисекунд < 0) {
            throw new IllegalArgumentException("Отрицательный таймаут: " + миллисекунд);
        }
        socket.setSoTimeout(миллисекунд);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void отправить(byte[] байты, String хост, int порт) throws IOException {
        Objects.requireNonNull(байты, "байты");
        АдресСети addr = new АдресСети(хост, порт);
        DatagramPacket packet = new DatagramPacket(байты, байты.length, InetAddress.getByName(addr.хост()), addr.порт());
        socket.send(packet);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void отправить_строку(String текст, String хост, int порт) throws IOException {
        Objects.requireNonNull(текст, "текст");
        отправить(текст.getBytes(StandardCharsets.UTF_8), хост, порт);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПакетUdp принять(int макс_байт) throws IOException {
        if (макс_байт < 1) {
            throw new IllegalArgumentException("макс_байт >= 1");
        }
        byte[] buf = new byte[макс_байт];
        DatagramPacket packet = new DatagramPacket(buf, buf.length);
        socket.receive(packet);
        byte[] exact = new byte[packet.getLength()];
        System.arraycopy(packet.getData(), packet.getOffset(), exact, 0, packet.getLength());
        String host = packet.getAddress() != null ? packet.getAddress().getHostAddress() : "127.0.0.1";
        return new ПакетUdp(exact, new АдресСети(host, packet.getPort()));
    }

    public void закрыть() {
        close();
    }

    @Override
    public void close() {
        socket.close();
    }
}
