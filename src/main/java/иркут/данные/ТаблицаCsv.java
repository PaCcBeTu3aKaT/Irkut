package иркут.данные;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Таблица CSV (RFC 4180) с поддержкой заголовков, произвольного разделителя и экранирования кавычками.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.данные")
public final class ТаблицаCsv {
    private final List<String> headers;
    private final Map<String, Integer> headerIndex = new LinkedHashMap<>();
    private final List<List<String>> rows = new ArrayList<>();

    public ТаблицаCsv(List<String> заголовки) {
        Objects.requireNonNull(заголовки, "заголовки");
        List<String> copy = new ArrayList<>(заголовки.size());
        for (int i = 0; i < заголовки.size(); i++) {
            String h = Objects.requireNonNull(заголовки.get(i), "заголовок");
            copy.add(h);
            headerIndex.putIfAbsent(h, i);
        }
        this.headers = List.copyOf(copy);
    }

    public ТаблицаCsv() {
        this.headers = List.of();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ТаблицаCsv разобрать(String текст) {
        return разобрать(текст, ',', true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ТаблицаCsv разобрать(String текст, char разделитель, boolean с_заголовками) {
        Objects.requireNonNull(текст, "текст");
        if (разделитель == '"' || разделитель == '\n' || разделитель == '\r') {
            throw new IllegalArgumentException("Недопустимый разделитель CSV");
        }
        List<List<String>> parsed = parseAllRows(текст, разделитель);
        if (parsed.isEmpty()) {
            return new ТаблицаCsv();
        }
        if (с_заголовками) {
            ТаблицаCsv table = new ТаблицаCsv(parsed.get(0));
            for (int i = 1; i < parsed.size(); i++) {
                table.добавить_строку(parsed.get(i));
            }
            return table;
        }
        ТаблицаCsv table = new ТаблицаCsv();
        for (List<String> row : parsed) {
            table.добавить_строку(row);
        }
        return table;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<String> заголовки() { return headers; }

    public int количество_строк() { return rows.size(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<List<String>> строки() { return List.copyOf(rows); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void добавить_строку(List<String> ячейки) {
        Objects.requireNonNull(ячейки, "ячейки");
        List<String> copy = new ArrayList<>(ячейки.size());
        for (String cell : ячейки) {
            copy.add(Objects.requireNonNull(cell, "ячейка"));
        }
        rows.add(List.copyOf(copy));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String ячейка(int строка, int столбец) {
        List<String> row = rows.get(Objects.checkIndex(строка, rows.size()));
        return row.get(Objects.checkIndex(столбец, row.size()));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String ячейка(int строка, String заголовок) {
        Objects.requireNonNull(заголовок, "заголовок");
        Integer col = headerIndex.get(заголовок);
        if (col == null) {
            throw new NoSuchElementException("Столбец не найден: " + заголовок);
        }
        return ячейка(строка, col);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String записать() {
        return записать(',');
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String записать(char разделитель) {
        StringBuilder sb = new StringBuilder();
        if (!headers.isEmpty()) {
            writeRow(sb, headers, разделитель);
        }
        for (List<String> row : rows) {
            if (sb.length() > 0) sb.append('\n');
            writeRow(sb, row, разделитель);
        }
        return sb.toString();
    }

    private static void writeRow(StringBuilder sb, List<String> cells, char sep) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) sb.append(sep);
            String cell = cells.get(i);
            boolean quote = cell.indexOf(sep) >= 0 || cell.indexOf('"') >= 0 || cell.indexOf('\n') >= 0 || cell.indexOf('\r') >= 0;
            if (!quote) {
                sb.append(cell);
            } else {
                sb.append('"');
                for (int j = 0; j < cell.length(); j++) {
                    char c = cell.charAt(j);
                    if (c == '"') sb.append("\"\"");
                    else sb.append(c);
                }
                sb.append('"');
            }
        }
    }

    private static List<List<String>> parseAllRows(String text, char sep) {
        List<List<String>> result = new ArrayList<>();
        if (text.isEmpty()) {
            return result;
        }
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        boolean fieldStarted = false;
        int n = text.length();

        for (int i = 0; i < n; i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < n && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    field.append(c);
                }
            } else {
                if (c == '"' && !fieldStarted) {
                    inQuotes = true;
                    fieldStarted = true;
                } else if (c == sep) {
                    row.add(field.toString());
                    field.setLength(0);
                    fieldStarted = false;
                } else if (c == '\r' || c == '\n') {
                    if (c == '\r' && i + 1 < n && text.charAt(i + 1) == '\n') {
                        i++;
                    }
                    row.add(field.toString());
                    result.add(List.copyOf(row));
                    row.clear();
                    field.setLength(0);
                    fieldStarted = false;
                } else {
                    field.append(c);
                    fieldStarted = true;
                }
            }
        }
        if (inQuotes) {
            throw new IllegalArgumentException("Незакрытая кавычка в CSV");
        }
        if (fieldStarted || !row.isEmpty()) {
            row.add(field.toString());
            result.add(List.copyOf(row));
        }
        return result;
    }
}
