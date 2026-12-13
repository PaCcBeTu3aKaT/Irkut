package иркут.документы;

import иркут.рантайм.IrkutMetadata;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Экспорт {@link Документ} в HTML, обычный текст и файлы.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.документы")
public final class ЭкспортДокумента {
    private ЭкспортДокумента() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String в_html(Документ документ) {
        Objects.requireNonNull(документ, "документ");
        StringBuilder sb = new StringBuilder();
        sb.append("<!DOCTYPE html><html lang=\"ru\"><head><meta charset=\"UTF-8\">");
        if (!документ.название().isEmpty()) {
            sb.append("<title>").append(escape(документ.название())).append("</title>");
        }
        sb.append("</head><body>");
        for (УзелДокумента n : документ.узлы()) {
            switch (n.тип()) {
                case ЗАГОЛОВОК -> sb.append("<h").append(n.уровень()).append('>')
                        .append(escape(n.текст())).append("</h").append(n.уровень()).append('>');
                case АБЗАЦ -> sb.append("<p>").append(escape(n.текст())).append("</p>");
                case ЦИТАТА -> sb.append("<blockquote>").append(escape(n.текст())).append("</blockquote>");
                case РАЗДЕЛИТЕЛЬ -> sb.append("<hr/>");
                case КОД -> sb.append("<pre><code>").append(escape(n.текст())).append("</code></pre>");
                case СПИСОК -> {
                    String tag = n.нумерованный() ? "ol" : "ul";
                    sb.append('<').append(tag).append('>');
                    for (String item : n.пункты()) {
                        sb.append("<li>").append(escape(item)).append("</li>");
                    }
                    sb.append("</").append(tag).append('>');
                }
                case ТАБЛИЦА -> {
                    sb.append("<table><thead><tr>");
                    for (String h : n.пункты()) sb.append("<th>").append(escape(h)).append("</th>");
                    sb.append("</tr></thead><tbody>");
                    for (List<String> row : n.строки()) {
                        sb.append("<tr>");
                        for (String cell : row) sb.append("<td>").append(escape(cell)).append("</td>");
                        sb.append("</tr>");
                    }
                    sb.append("</tbody></table>");
                }
            }
        }
        sb.append("</body></html>");
        return sb.toString();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String в_текст(Документ документ) {
        Objects.requireNonNull(документ, "документ");
        StringBuilder sb = new StringBuilder();
        for (УзелДокумента n : документ.узлы()) {
            if (sb.length() > 0) sb.append("\n\n");
            switch (n.тип()) {
                case ЗАГОЛОВОК, АБЗАЦ, ЦИТАТА, КОД -> sb.append(n.текст());
                case РАЗДЕЛИТЕЛЬ -> sb.append("---");
                case СПИСОК -> {
                    for (int i = 0; i < n.пункты().size(); i++) {
                        if (i > 0) sb.append('\n');
                        sb.append(n.нумерованный() ? (i + 1) + ". " : "• ").append(n.пункты().get(i));
                    }
                }
                case ТАБЛИЦА -> {
                    sb.append(String.join("\t", n.пункты()));
                    for (List<String> row : n.строки()) {
                        sb.append('\n').append(String.join("\t", row));
                    }
                }
            }
        }
        return sb.toString();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static void сохранить_html(Документ документ, Path путь) throws IOException {
        save(путь, в_html(документ));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static void сохранить_markdown(Документ документ, Path путь) throws IOException {
        save(путь, документ.в_markdown());
    }

    private static void save(Path path, String text) throws IOException {
        Objects.requireNonNull(path, "путь");
        Path parent = path.toAbsolutePath().normalize().getParent();
        if (parent != null) Files.createDirectories(parent);
        Files.writeString(path, text, StandardCharsets.UTF_8);
    }

    private static String escape(String s) {
        StringBuilder out = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }
}
