package иркут.базы;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Неизменяемая строка результата SQL-запроса с доступом по имени столбца или индексу.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.базы")
public final class СтрокаБД {
    private final List<String> columns;
    private final List<Object> values;
    private final Map<String, Integer> byName = new LinkedHashMap<>();

    СтрокаБД(List<String> columns, List<Object> values) {
        this.columns = List.copyOf(columns);
        this.values = java.util.Collections.unmodifiableList(new ArrayList<>(values));
        for (int i = 0; i < this.columns.size(); i++) {
            byName.putIfAbsent(this.columns.get(i).toLowerCase(Locale.ROOT), i);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<String> столбцы() { return columns; }

    public int размер() { return values.size(); }

    private int indexOf(String col) {
        Objects.requireNonNull(col, "столбец");
        Integer idx = byName.get(col.toLowerCase(Locale.ROOT));
        if (idx == null) {
            throw new NoSuchElementException("Столбец не найден: " + col);
        }
        return idx;
    }

    public Object значение(int индекс) {
        return values.get(Objects.checkIndex(индекс, values.size()));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public Object значение(String столбец) {
        return значение(indexOf(столбец));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean пусто_ли(String столбец) {
        return значение(столбец) == null;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public int целое32(String столбец, int по_умолчанию) {
        Object v = значение(столбец);
        return v instanceof Number n ? n.intValue() : по_умолчанию;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public long целое64(String столбец, long по_умолчанию) {
        Object v = значение(столбец);
        return v instanceof Number n ? n.longValue() : по_умолчанию;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public double дробное64(String столбец, double по_умолчанию) {
        Object v = значение(столбец);
        return v instanceof Number n ? n.doubleValue() : по_умолчанию;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean логическое(String столбец, boolean по_умолчанию) {
        Object v = значение(столбец);
        if (v instanceof Boolean b) return b;
        if (v instanceof Number n) return n.intValue() != 0;
        return по_умолчанию;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String строка(String столбец, String по_умолчанию) {
        Objects.requireNonNull(по_умолчанию, "по_умолчанию");
        Object v = значение(столбец);
        return v != null ? String.valueOf(v) : по_умолчанию;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public byte[] байты(String столбец) {
        Object v = значение(столбец);
        return v instanceof byte[] arr ? arr.clone() : new byte[0];
    }
}
