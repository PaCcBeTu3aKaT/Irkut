package иркут.базы;

import иркут.рантайм.IrkutMetadata;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Последовательное и идемпотентное применение версионных миграций к базе данных.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.базы")
public final class МиграторБД {
    private static final String TABLE = "_irkut_migrations";

    private МиграторБД() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static int применить(СоединениеБД соединение, List<МиграцияБД> миграции) throws SQLException {
        Objects.requireNonNull(соединение, "соединение");
        Objects.requireNonNull(миграции, "миграции");

        соединение.выполнить(
                "CREATE TABLE IF NOT EXISTS " + TABLE + " (version INT PRIMARY KEY, name VARCHAR(255) NOT NULL, applied_at BIGINT NOT NULL)"
        );

        ТаблицаЗапроса appliedTable = соединение.запросить("SELECT version FROM " + TABLE);
        Set<Integer> applied = new HashSet<>();
        for (СтрокаБД row : appliedTable.строки()) {
            applied.add(row.целое32("version", 0));
        }

        List<МиграцияБД> sorted = new ArrayList<>(миграции);
        sorted.sort(Comparator.comparingInt(МиграцияБД::версия));

        Set<Integer> seenVersions = new HashSet<>();
        for (МиграцияБД m : sorted) {
            if (!seenVersions.add(m.версия())) {
                throw new IllegalArgumentException("Дублирующаяся версия миграции: " + m.версия());
            }
        }

        int count = 0;
        for (МиграцияБД m : sorted) {
            if (applied.contains(m.версия())) {
                continue;
            }
            соединение.транзакция(conn -> {
                try {
                    conn.выполнить(m.команда());
                    conn.выполнить(
                            "INSERT INTO " + TABLE + " (version, name, applied_at) VALUES (?, ?, ?)",
                            m.версия(), m.имя(), System.currentTimeMillis()
                    );
                } catch (SQLException e) {
                    throw new RuntimeException(e);
                }
                return null;
            });
            count++;
        }
        return count;
    }
}
