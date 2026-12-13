package иркут.сеть;

import иркут.рантайм.IrkutMetadata;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Многопоточный TCP-сервер, обслуживающий входящие соединения в виртуальных потоках.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.сеть")
public final class СерверTcp implements AutoCloseable {
    private final ServerSocket serverSocket;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private volatile boolean running;

    private СерверTcp(ServerSocket serverSocket) {
        this.serverSocket = serverSocket;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static СерверTcp запустить(int порт, Consumer<СокетTcp> обработчик) throws IOException {
        return запустить("127.0.0.1", порт, обработчик);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static СерверTcp запустить(String хост, int порт, Consumer<СокетTcp> обработчик) throws IOException {
        АдресСети addr = new АдресСети(хост, порт);
        Objects.requireNonNull(обработчик, "обработчик");
        ServerSocket ss = new ServerSocket(addr.порт(), 50, InetAddress.getByName(addr.хост()));
        СерверTcp server = new СерверTcp(ss);
        server.startAcceptLoop(обработчик);
        return server;
    }

    private void startAcceptLoop(Consumer<СокетTcp> handler) {
        running = true;
        executor.execute(() -> {
            while (running && !serverSocket.isClosed()) {
                try {
                    Socket accepted = serverSocket.accept();
                    executor.execute(() -> {
                        try (СокетTcp conn = new СокетTcp(accepted)) {
                            handler.accept(conn);
                        } catch (IOException ignored) {}
                    });
                } catch (IOException e) {
                    if (running) {
                        running = false;
                    }
                    break;
                }
            }
        });
    }

    public int порт() { return serverSocket.getLocalPort(); }
    public boolean работает() { return running && !serverSocket.isClosed(); }

    public void закрыть() throws IOException {
        close();
    }

    @Override
    public void close() throws IOException {
        running = false;
        serverSocket.close();
        executor.close();
    }
}
