package иркут.базы;

import иркут.рантайм.IrkutMetadata;
import java.util.List;
import java.util.Objects;

/**
 * Материализованный результат SQL-запроса SELECT.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.базы")
public final class ТаблицаЗапроса {
    private final List<String> columns;
    private final List<СтрокаБД> rows;

    ТаблицаЗапроса(List<String> columns, List<СтрокаБД> rows) {
        this.columns = List.copyOf(columns);
        this.rows = List.copyOf(rows);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<String> столбцы() { return columns; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<СтрокаБД> строки() { return rows; }

    public int количество() { return rows.size(); }
    public boolean пустая() { return rows.isEmpty(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public СтрокаБД строка(int индекс) {
        return rows.get(Objects.checkIndex(индекс, rows.size()));
    }

    public СтрокаБД первая() {
        return rows.isEmpty() ? null : rows.get(0);
    }
}
