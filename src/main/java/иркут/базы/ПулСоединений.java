package иркут.базы;

import иркут.рантайм.IrkutMetadata;
import java.sql.SQLException;
import java.sql.Connection;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.ArrayDeque;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Потокобезопасный пул соединений {@link СоединениеБД} с ограничением размера.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.базы")
public final class ПулСоединений implements AutoCloseable {
    @FunctionalInterface
    public interface ФабрикаСоединений {
        СоединениеБД открыть() throws SQLException;
    }

    private final int maxConnections;
    private final ФабрикаСоединений factory;
    private final ArrayDeque<Connection> idle = new ArrayDeque<>();
    private final Map<СоединениеБД, Connection> leased = new IdentityHashMap<>();
    private final Map<Connection, Boolean> physical = new IdentityHashMap<>();
    private int totalActive;
    private boolean closed;

    public ПулСоединений(int макс_соединений, ФабрикаСоединений фабрика) {
        if (макс_соединений < 1) {
            throw new IllegalArgumentException("Максимум соединений должен быть >= 1: " + макс_соединений);
        }
        this.maxConnections = макс_соединений;
        this.factory = Objects.requireNonNull(фабрика, "фабрика");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ПулСоединений для_url(String url, int макс_соединений) {
        Objects.requireNonNull(url, "url");
        return new ПулСоединений(макс_соединений, () -> СоединениеБД.открыть(url));
    }

    public synchronized int всего_открыто() { return totalActive; }
    public synchronized int свободно() { return idle.size(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public synchronized СоединениеБД взять() throws SQLException {
        while (true) {
            if (closed) throw new IllegalStateException("Пул соединений закрыт");
            while (!idle.isEmpty()) {
                Connection conn = idle.removeFirst();
                try { if (!conn.isClosed()) return lease(conn); }
                catch (SQLException ignored) {}
                discard(conn);
            }
            if (totalActive < maxConnections) {
                СоединениеБД created = Objects.requireNonNull(factory.открыть(), "Фабрика вернула null");
                Connection conn = created.исходное();
                if (physical.containsKey(conn)) throw new SQLException("Фабрика повторно выдала активное соединение");
                if (conn.isClosed()) throw new SQLException("Фабрика выдала закрытое соединение");
                physical.put(conn, Boolean.TRUE);
                totalActive++;
                return lease(conn);
            }
            try { wait(); }
            catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new SQLException("Ожидание свободного соединения прервано", interrupted);
            }
        }
    }

    private СоединениеБД lease(Connection conn) {
        СоединениеБД handle = СоединениеБД.обернуть(conn);
        leased.put(handle, conn);
        return handle;
    }

    private void discard(Connection conn) {
        physical.remove(conn);
        totalActive--;
        try { conn.close(); } catch (SQLException ignored) {}
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public synchronized void вернуть(СоединениеБД соединение) {
        Objects.requireNonNull(соединение, "соединение");
        Connection conn = leased.remove(соединение);
        if (conn == null) throw new IllegalArgumentException("Соединение не выдано этим пулом или уже возвращено");
        соединение.invalidateLease();
        boolean valid = false;
        if (!closed) {
            try {
                if (!conn.isClosed()) {
                    if (!conn.getAutoCommit()) {
                        conn.rollback();
                        conn.setAutoCommit(true);
                    }
                    conn.clearWarnings();
                    valid = true;
                }
            } catch (SQLException | RuntimeException ignored) {}
        }
        if (valid) idle.addLast(conn); else discard(conn);
        notifyAll();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public <T> T с_соединением(Function<СоединениеБД, T> действие) throws SQLException {
        Objects.requireNonNull(действие, "действие");
        СоединениеБД conn = взять();
        try {
            return действие.apply(conn);
        } finally {
            вернуть(conn);
        }
    }

    public void закрыть() throws SQLException {
        close();
    }

    @Override
    public synchronized void close() throws SQLException {
        if (closed) {
            return;
        }
        closed = true;
        SQLException first = null;
        while (!idle.isEmpty()) {
            Connection conn = idle.removeFirst();
            physical.remove(conn);
            totalActive--;
            try {
                conn.close();
            } catch (SQLException e) {
                if (first == null) first = e;
                else first.addSuppressed(e);
            }
        }
        notifyAll();
        if (first != null) {
            throw first;
        }
    }
}
