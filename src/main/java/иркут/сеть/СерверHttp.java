package иркут.сеть;

import com.sun.net.httpserver.HttpServer;
import иркут.рантайм.IrkutMetadata;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Objects;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Лёгкий встроенный HTTP-сервер на базе виртуальных потоков JDK 27.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.сеть")
public final class СерверHttp implements AutoCloseable {
    private final HttpServer server;
    private volatile boolean started;

    private СерверHttp(HttpServer server) {
        this.server = server;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static СерверHttp создать(int порт) throws IOException {
        return создать("127.0.0.1", порт);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static СерверHttp создать(String хост, int порт) throws IOException {
        АдресСети addr = new АдресСети(хост, порт);
        HttpServer srv = HttpServer.create(new InetSocketAddress(addr.хост(), addr.порт()), 0);
        srv.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        return new СерверHttp(srv);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public СерверHttp маршрут(String путь, Consumer<ОбменHttp> обработчик) {
        Objects.requireNonNull(путь, "путь");
        Objects.requireNonNull(обработчик, "обработчик");
        server.createContext(путь, exchange -> {
            try (exchange) {
                обработчик.accept(new ОбменHttp(exchange));
            }
        });
        return this;
    }

    public int порт() {
        return server.getAddress().getPort();
    }

    public void запустить() {
        if (!started) {
            started = true;
            server.start();
        }
    }

    public void остановить() {
        server.stop(0);
        started = false;
    }

    public void закрыть() {
        close();
    }

    @Override
    public void close() {
        остановить();
    }
}
