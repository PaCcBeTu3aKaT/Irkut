package иркут.документы;

import иркут.рантайм.IrkutMetadata;
import java.util.List;
import java.util.Objects;

/**
 * Неизменяемый структурный блок документа (заголовок, абзац, список, код, цитата, таблица, разделитель).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.документы")
public final class УзелДокумента {
    private final ТипУзлаДокумента type;
    private final int level;
    private final boolean ordered;
    private final String text;
    private final String language;
    private final List<String> items;
    private final List<List<String>> rows;

    УзелДокумента(
            ТипУзлаДокумента type,
            int level,
            boolean ordered,
            String text,
            String language,
            List<String> items,
            List<List<String>> rows) {
        this.type = Objects.requireNonNull(type);
        this.level = level;
        this.ordered = ordered;
        this.text = Objects.requireNonNull(text);
        this.language = Objects.requireNonNull(language);
        this.items = List.copyOf(items);
        this.rows = rows.stream().map(List::copyOf).toList();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТипУзлаДокумента тип() { return type; }

    public int уровень() { return level; }
    public boolean нумерованный() { return ordered; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String текст() { return text; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String язык() { return language; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<String> пункты() { return items; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<List<String>> строки() { return rows; }
}
