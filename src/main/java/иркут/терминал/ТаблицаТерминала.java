package иркут.терминал;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Форматирование текстовых таблиц с автоподбором ширины столбцов и опциональной рамкой.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.терминал")
public final class ТаблицаТерминала {
    private List<String> headers = List.of();
    private final List<List<String>> rows = new ArrayList<>();
    private boolean bordered = true;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ТаблицаТерминала создать() {
        return new ТаблицаТерминала();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ТаблицаТерминала заголовки(List<String> столбцы) {
        Objects.requireNonNull(столбцы, "столбцы");
        for (String s : столбцы) Objects.requireNonNull(s, "столбец");
        this.headers = List.copyOf(столбцы);
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ТаблицаТерминала строка(List<String> ячейки) {
        Objects.requireNonNull(ячейки, "ячейки");
        for (String c : ячейки) Objects.requireNonNull(c, "ячейка");
        this.rows.add(List.copyOf(ячейки));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ТаблицаТерминала с_рамкой(boolean значение) {
        this.bordered = значение;
        return this;
    }

    public int количество_строк() {
        return rows.size();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String отрисовать() {
        int cols = headers.size();
        for (List<String> r : rows) {
            cols = Math.max(cols, r.size());
        }
        if (cols == 0) return "";
        int[] widths = new int[cols];
        for (int c = 0; c < headers.size(); c++) {
            widths[c] = Math.max(widths[c], headers.get(c).length());
        }
        for (List<String> r : rows) {
            for (int c = 0; c < r.size(); c++) {
                widths[c] = Math.max(widths[c], r.get(c).length());
            }
        }

        StringBuilder sb = new StringBuilder();
        String sep = separator(widths);
        if (bordered) sb.append(sep).append('\n');
        if (!headers.isEmpty()) {
            appendRow(sb, headers, widths);
            sb.append('\n');
            if (bordered) sb.append(sep).append('\n');
        }
        for (List<String> r : rows) {
            appendRow(sb, r, widths);
            sb.append('\n');
        }
        if (bordered) sb.append(sep);
        return sb.toString().stripTrailing();
    }

    private void appendRow(StringBuilder sb, List<String> row, int[] widths) {
        if (bordered) sb.append('|');
        for (int c = 0; c < widths.length; c++) {
            String cell = c < row.size() ? row.get(c) : "";
            if (bordered) sb.append(' ');
            else if (c > 0) sb.append("  ");
            sb.append(cell);
            for (int p = cell.length(); p < widths[c]; p++) sb.append(' ');
            if (bordered) sb.append(" |");
        }
    }

    private static String separator(int[] widths) {
        StringBuilder sb = new StringBuilder("+");
        for (int w : widths) {
            sb.append("-".repeat(w + 2)).append('+');
        }
        return sb.toString();
    }
}
