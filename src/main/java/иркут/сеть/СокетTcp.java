package иркут.сеть;

import иркут.рантайм.IrkutMetadata;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Клиентское или принятое сервером TCP-соединение.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.сеть")
public final class СокетTcp implements AutoCloseable {
    private final Socket socket;
    private BufferedReader reader;

    СокетTcp(Socket socket) {
        this.socket = Objects.requireNonNull(socket);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static СокетTcp подключиться(String хост, int порт, int таймаут_мс) throws IOException {
        if (таймаут_мс < 0) {
            throw new IllegalArgumentException("Отрицательный таймаут: " + таймаут_мс);
        }
        АдресСети addr = new АдресСети(хост, порт);
        Socket sock = new Socket();
        try {
            sock.connect(addr.в_адрес_сокет(), таймаут_мс);
            if (таймаут_мс > 0) {
                sock.setSoTimeout(таймаут_мс);
            }
            return new СокетTcp(sock);
        } catch (IOException | RuntimeException e) {
            try { sock.close(); } catch (IOException ignored) {}
            throw e;
        }
    }

    public int локальный_порт() { return socket.getLocalPort(); }
    public int удалённый_порт() { return socket.getPort(); }
    public boolean закрыт() { return socket.isClosed(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void отправить(byte[] байты) throws IOException {
        Objects.requireNonNull(байты, "байты");
        OutputStream out = socket.getOutputStream();
        out.write(байты);
        out.flush();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void отправить_строку(String строка) throws IOException {
        Objects.requireNonNull(строка, "строка");
        отправить((строка + "\n").getBytes(StandardCharsets.UTF_8));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public byte[] прочитать(int макс_байт) throws IOException {
        if (макс_байт < 1) {
            throw new IllegalArgumentException("макс_байт >= 1");
        }
        InputStream in = socket.getInputStream();
        byte[] buf = new byte[макс_байт];
        int n = in.read(buf);
        if (n <= 0) {
            return new byte[0];
        }
        if (n == buf.length) {
            return buf;
        }
        byte[] exact = new byte[n];
        System.arraycopy(buf, 0, exact, 0, n);
        return exact;
    }

    public String прочитать_строку() throws IOException {
        if (reader == null) {
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        }
        return reader.readLine();
    }

    public void закрыть() throws IOException {
        close();
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
