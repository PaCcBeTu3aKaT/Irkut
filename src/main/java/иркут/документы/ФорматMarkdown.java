package иркут.документы;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Разбор и запись документов в формате Markdown (заголовки, абзацы, списки, цитаты, код, таблицы, разделители).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.документы")
public final class ФорматMarkdown {
    private ФорматMarkdown() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static Документ разобрать(String markdown) {
        Objects.requireNonNull(markdown, "markdown");
        Документ doc = new Документ();
        String[] lines = markdown.replace("\r\n", "\n").split("\n", -1);
        int i = 0;
        while (i < lines.length) {
            String line = lines[i];
            String trimmed = line.trim();
            if (trimmed.isEmpty()) {
                i++;
                continue;
            }
            if (trimmed.startsWith("```")) {
                String lang = trimmed.substring(3).trim();
                StringBuilder code = new StringBuilder();
                i++;
                while (i < lines.length && !lines[i].trim().startsWith("```")) {
                    if (code.length() > 0) code.append('\n');
                    code.append(lines[i]);
                    i++;
                }
                if (i < lines.length) i++;
                doc.код(lang, code.toString());
                continue;
            }
            if (trimmed.equals("---") || trimmed.equals("***")) {
                doc.разделитель();
                i++;
                continue;
            }
            int headingLevel = countLeadingHashes(trimmed);
            if (headingLevel >= 1 && headingLevel <= 6 && trimmed.length() > headingLevel && trimmed.charAt(headingLevel) == ' ') {
                String text = trimmed.substring(headingLevel + 1).trim();
                if (headingLevel == 1 && doc.название().isEmpty()) {
                    doc.название(text);
                }
                doc.заголовок(headingLevel, text);
                i++;
                continue;
            }
            if (trimmed.startsWith(">")) {
                StringBuilder quote = new StringBuilder();
                while (i < lines.length && lines[i].trim().startsWith(">")) {
                    if (quote.length() > 0) quote.append('\n');
                    String q = lines[i].trim().substring(1).trim();
                    quote.append(q);
                    i++;
                }
                doc.цитата(quote.toString());
                continue;
            }
            if (isBulletItem(trimmed) || isOrderedItem(trimmed)) {
                boolean ordered = isOrderedItem(trimmed);
                List<String> items = new ArrayList<>();
                while (i < lines.length) {
                    String t = lines[i].trim();
                    if (ordered && isOrderedItem(t)) {
                        int dot = t.indexOf('.');
                        items.add(t.substring(dot + 1).trim());
                        i++;
                    } else if (!ordered && isBulletItem(t)) {
                        items.add(t.substring(2).trim());
                        i++;
                    } else {
                        break;
                    }
                }
                doc.список(ordered, items);
                continue;
            }
            if (trimmed.startsWith("|") && i + 1 < lines.length && isTableSeparator(lines[i + 1].trim())) {
                List<String> headers = splitTableRow(trimmed);
                i += 2;
                List<List<String>> rows = new ArrayList<>();
                while (i < lines.length && lines[i].trim().startsWith("|")) {
                    rows.add(splitTableRow(lines[i].trim()));
                    i++;
                }
                doc.таблица(headers, rows);
                continue;
            }
            StringBuilder para = new StringBuilder();
            while (i < lines.length) {
                String t = lines[i].trim();
                if (t.isEmpty() || t.startsWith("```") || t.startsWith("#") || t.startsWith(">") || isBulletItem(t) || isOrderedItem(t) || t.equals("---")) {
                    break;
                }
                if (para.length() > 0) para.append(' ');
                para.append(t);
                i++;
            }
            doc.абзац(para.toString());
        }
        return doc;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String записать(Документ документ) {
        Objects.requireNonNull(документ, "документ");
        StringBuilder sb = new StringBuilder();
        for (УзелДокумента node : документ.узлы()) {
            if (sb.length() > 0) sb.append("\n\n");
            switch (node.тип()) {
                case ЗАГОЛОВОК -> sb.append("#".repeat(node.уровень())).append(' ').append(node.текст());
                case АБЗАЦ -> sb.append(node.текст());
                case ЦИТАТА -> {
                    for (String line : node.текст().split("\n", -1)) {
                        sb.append("> ").append(line).append('\n');
                    }
                    sb.setLength(sb.length() - 1);
                }
                case КОД -> sb.append("```").append(node.язык()).append('\n').append(node.текст()).append("\n```");
                case РАЗДЕЛИТЕЛЬ -> sb.append("---");
                case СПИСОК -> {
                    List<String> items = node.пункты();
                    for (int idx = 0; idx < items.size(); idx++) {
                        if (idx > 0) sb.append('\n');
                        if (node.нумерованный()) sb.append(idx + 1).append(". ").append(items.get(idx));
                        else sb.append("- ").append(items.get(idx));
                    }
                }
                case ТАБЛИЦА -> {
                    List<String> headers = node.пункты();
                    writeMdRow(sb, headers);
                    sb.append('\n');
                    sb.append('|');
                    for (int c = 0; c < headers.size(); c++) sb.append(" --- |");
                    for (List<String> row : node.строки()) {
                        sb.append('\n');
                        writeMdRow(sb, row);
                    }
                }
            }
        }
        return sb.toString();
    }

    private static void writeMdRow(StringBuilder sb, List<String> cells) {
        sb.append('|');
        for (String c : cells) {
            sb.append(' ').append(c).append(" |");
        }
    }

    private static int countLeadingHashes(String s) {
        int c = 0;
        while (c < s.length() && s.charAt(c) == '#') c++;
        return c;
    }

    private static boolean isBulletItem(String s) {
        return s.startsWith("- ") || s.startsWith("* ");
    }

    private static boolean isOrderedItem(String s) {
        int dot = s.indexOf(". ");
        if (dot <= 0) return false;
        for (int i = 0; i < dot; i++) {
            if (!Character.isDigit(s.charAt(i))) return false;
        }
        return true;
    }

    private static boolean isTableSeparator(String s) {
        return s.startsWith("|") && s.contains("---");
    }

    private static List<String> splitTableRow(String line) {
        String inner = line;
        if (inner.startsWith("|")) inner = inner.substring(1);
        if (inner.endsWith("|")) inner = inner.substring(0, inner.length() - 1);
        String[] parts = inner.split("\\|", -1);
        List<String> out = new ArrayList<>(parts.length);
        for (String p : parts) out.add(p.trim());
        return out;
    }
}
