package иркут.документы;

import иркут.рантайм.IrkutMetadata;
import java.util.Map;
import java.util.Objects;

/**
 * Шаблонизатор документов и текстов с подстановкой {@code {{ключ}}} и условными блоками {@code {{#ключ}}...{{/ключ}}}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.документы")
public final class ШаблонДокумента {
    private final String template;

    public ШаблонДокумента(String шаблон) {
        this.template = Objects.requireNonNull(шаблон, "шаблон");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String исходный_текст() { return template; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String подставить(Map<String, ?> значения) {
        Objects.requireNonNull(значения, "значения");
        return render(template, значения);
    }

    private static String render(String src, Map<String, ?> vars) {
        StringBuilder out = new StringBuilder(src.length());
        int pos = 0;
        while (pos < src.length()) {
            int open = src.indexOf("{{", pos);
            if (open < 0) {
                out.append(src, pos, src.length());
                break;
            }
            out.append(src, pos, open);
            int close = src.indexOf("}}", open + 2);
            if (close < 0) {
                out.append(src, open, src.length());
                break;
            }
            String token = src.substring(open + 2, close).trim();
            if (token.startsWith("#")) {
                String key = token.substring(1).trim();
                String endTag = "{{/" + key + "}}";
                int endIdx = src.indexOf(endTag, close + 2);
                if (endIdx < 0) {
                    throw new IllegalArgumentException("Незакрытый блок шаблона: " + token);
                }
                String inner = src.substring(close + 2, endIdx);
                Object cond = vars.get(key);
                if (isTruthy(cond)) {
                    out.append(render(inner, vars));
                }
                pos = endIdx + endTag.length();
            } else {
                Object val = vars.get(token);
                if (val != null) {
                    out.append(val);
                }
                pos = close + 2;
            }
        }
        return out.toString();
    }

    private static boolean isTruthy(Object val) {
        if (val == null) return false;
        if (val instanceof Boolean b) return b;
        if (val instanceof Number n) return n.doubleValue() != 0.0;
        if (val instanceof String s) return !s.isEmpty();
        if (val instanceof java.util.Collection<?> c) return !c.isEmpty();
        return true;
    }
}
