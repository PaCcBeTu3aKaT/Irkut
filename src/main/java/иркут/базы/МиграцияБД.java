package иркут.базы;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Описание одной версионной миграции схемы базы данных.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.базы")
public final class МиграцияБД {
    private final int version;
    private final String name;
    private final String sql;

    public МиграцияБД(int версия, String имя, String sql) {
        if (версия < 1) {
            throw new IllegalArgumentException("Версия миграции должна быть >= 1: " + версия);
        }
        this.version = версия;
        this.name = Objects.requireNonNull(имя, "имя");
        if (имя.isBlank()) {
            throw new IllegalArgumentException("Пустое имя миграции");
        }
        this.sql = Objects.requireNonNull(sql, "sql");
        if (sql.isBlank()) {
            throw new IllegalArgumentException("Пустой SQL миграции");
        }
    }

    public int версия() { return version; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String имя() { return name; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String команда() { return sql; }
}
