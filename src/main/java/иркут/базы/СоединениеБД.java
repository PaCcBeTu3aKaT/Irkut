package иркут.базы;

import иркут.рантайм.IrkutMetadata;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * Обёртка над JDBC-соединением с параметризованными запросами и транзакциями.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.базы")
public final class СоединениеБД implements AutoCloseable {
    private final Connection connection;
    private volatile boolean released;
    private void requireLease() { if (released) throw new IllegalStateException("Соединение возвращено в пул"); }
    void invalidateLease() { released = true; }

    private СоединениеБД(Connection connection) {
        this.connection = Objects.requireNonNull(connection, "connection");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static СоединениеБД открыть(String url) throws SQLException {
        Objects.requireNonNull(url, "url");
        return new СоединениеБД(DriverManager.getConnection(url));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static СоединениеБД открыть(String url, String пользователь, String пароль) throws SQLException {
        Objects.requireNonNull(url, "url");
        Objects.requireNonNull(пользователь, "пользователь");
        Objects.requireNonNull(пароль, "пароль");
        return new СоединениеБД(DriverManager.getConnection(url, пользователь, пароль));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static СоединениеБД обернуть(Connection jdbc_соединение) {
        return new СоединениеБД(jdbc_соединение);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Connection исходное() { requireLease(); return connection; }

    public boolean закрыто() throws SQLException {
        return released || connection.isClosed();
    }

    public int выполнить(String sql, Object... параметры) throws SQLException {
        return выполнить_список(sql, параметры == null ? List.of() : java.util.Arrays.asList(параметры));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public int выполнить_список(String sql, List<?> параметры) throws SQLException {
        Objects.requireNonNull(sql, "sql");
        Objects.requireNonNull(параметры, "параметры");
        requireLease();
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            bind(stmt, параметры);
            return stmt.executeUpdate();
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ТаблицаЗапроса запросить(String sql, Object... параметры) throws SQLException {
        return запросить_список(sql, параметры == null ? List.of() : java.util.Arrays.asList(параметры));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ТаблицаЗапроса запросить_список(String sql, List<?> параметры) throws SQLException {
        Objects.requireNonNull(sql, "sql");
        Objects.requireNonNull(параметры, "параметры");
        requireLease();
        try (PreparedStatement stmt = connection.prepareStatement(sql)) {
            bind(stmt, параметры);
            try (ResultSet rs = stmt.executeQuery()) {
                ResultSetMetaData meta = rs.getMetaData();
                int colCount = meta.getColumnCount();
                List<String> cols = new ArrayList<>(colCount);
                for (int i = 1; i <= colCount; i++) {
                    String label = meta.getColumnLabel(i);
                    cols.add(label != null && !label.isEmpty() ? label : meta.getColumnName(i));
                }
                List<СтрокаБД> rows = new ArrayList<>();
                while (rs.next()) {
                    List<Object> vals = new ArrayList<>(colCount);
                    for (int i = 1; i <= colCount; i++) {
                        vals.add(rs.getObject(i));
                    }
                    rows.add(new СтрокаБД(cols, vals));
                }
                return new ТаблицаЗапроса(cols, rows);
            }
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public <T> T транзакция(Function<СоединениеБД, T> действие) throws SQLException {
        Objects.requireNonNull(действие, "действие");
        requireLease();
        boolean prevAuto = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            T result = действие.apply(this);
            connection.commit();
            return result;
        } catch (Throwable err) {
            try {
                connection.rollback();
            } catch (SQLException rbErr) {
                err.addSuppressed(rbErr);
            }
            if (err instanceof SQLException sqlEx) throw sqlEx;
            if (err instanceof RuntimeException re) throw re;
            if (err instanceof Error e) throw e;
            throw new SQLException("Ошибка в транзакции", err);
        } finally {
            try {
                connection.setAutoCommit(prevAuto);
            } catch (SQLException ignored) {}
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void транзакция(Runnable действие) throws SQLException {
        Objects.requireNonNull(действие, "действие");
        транзакция(conn -> {
            действие.run();
            return null;
        });
    }

    private static void bind(PreparedStatement stmt, List<?> params) throws SQLException {
        for (int i = 0; i < params.size(); i++) {
            stmt.setObject(i + 1, params.get(i));
        }
    }

    public void закрыть() throws SQLException {
        close();
    }

    @Override
    public void close() throws SQLException {
        if (!released) connection.close();
    }
}
