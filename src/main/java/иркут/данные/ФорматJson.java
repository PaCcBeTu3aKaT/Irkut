package иркут.данные;

import иркут.рантайм.IrkutMetadata;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Разбор и сериализация JSON (RFC 8259) без внешних зависимостей.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.данные")
public final class ФорматJson {
    private static final int MAX_DEPTH = 512;

    private ФорматJson() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static УзелДанных разобрать(String json) {
        Objects.requireNonNull(json, "json");
        Parser parser = new Parser(json);
        parser.skipWs();
        УзелДанных root = parser.readValue(0);
        parser.skipWs();
        if (!parser.eof()) {
            throw parser.error("Лишние символы после конца JSON");
        }
        return root;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String записать(УзелДанных узел) {
        return write(узел, false);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static String записать_красиво(УзелДанных узел) {
        return write(узел, true);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static УзелДанных читать(Path путь) throws IOException {
        Objects.requireNonNull(путь, "путь");
        return разобрать(Files.readString(путь, StandardCharsets.UTF_8));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static void сохранить(УзелДанных узел, Path путь, boolean красиво) throws IOException {
        Objects.requireNonNull(узел, "узел");
        Objects.requireNonNull(путь, "путь");
        Path parent = путь.toAbsolutePath().normalize().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Files.writeString(путь, красиво ? записать_красиво(узел) : записать(узел), StandardCharsets.UTF_8);
    }

    private static String write(УзелДанных node, boolean pretty) {
        Objects.requireNonNull(node, "узел");
        StringBuilder sb = new StringBuilder();
        writeNode(sb, node, pretty, 0);
        return sb.toString();
    }

    private static void writeNode(StringBuilder sb, УзелДанных node, boolean pretty, int depth) {
        switch (node.тип()) {
            case ПУСТО -> sb.append("null");
            case ЛОГИЧЕСКОЕ -> sb.append(node.логическое() ? "true" : "false");
            case ЦЕЛОЕ -> sb.append(node.целое());
            case ДРОБНОЕ -> sb.append(node.дробное());
            case СТРОКА -> writeEscapedString(sb, node.строка());
            case МАССИВ -> {
                List<УзелДанных> items = node.rawArray();
                if (items.isEmpty()) {
                    sb.append("[]");
                    return;
                }
                sb.append('[');
                for (int i = 0; i < items.size(); i++) {
                    if (i > 0) sb.append(',');
                    if (pretty) {
                        sb.append('\n');
                        indent(sb, depth + 1);
                    }
                    writeNode(sb, items.get(i), pretty, depth + 1);
                }
                if (pretty) {
                    sb.append('\n');
                    indent(sb, depth);
                }
                sb.append(']');
            }
            case ОБЪЕКТ -> {
                Map<String, УзелДанных> fields = node.rawObject();
                if (fields.isEmpty()) {
                    sb.append("{}");
                    return;
                }
                sb.append('{');
                int idx = 0;
                for (Map.Entry<String, УзелДанных> e : fields.entrySet()) {
                    if (idx++ > 0) sb.append(',');
                    if (pretty) {
                        sb.append('\n');
                        indent(sb, depth + 1);
                    }
                    writeEscapedString(sb, e.getKey());
                    sb.append(pretty ? ": " : ":");
                    writeNode(sb, e.getValue(), pretty, depth + 1);
                }
                if (pretty) {
                    sb.append('\n');
                    indent(sb, depth);
                }
                sb.append('}');
            }
        }
    }

    private static void indent(StringBuilder sb, int depth) {
        for (int i = 0; i < depth; i++) {
            sb.append("  ");
        }
    }

    private static void writeEscapedString(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        sb.append('"');
    }

    private static final class Parser {
        private final String src;
        private int pos;
        private int line = 1;
        private int col = 1;

        Parser(String src) {
            this.src = src;
        }

        boolean eof() { return pos >= src.length(); }

        char peek() { return src.charAt(pos); }

        char next() {
            char c = src.charAt(pos++);
            if (c == '\n') {
                line++;
                col = 1;
            } else {
                col++;
            }
            return c;
        }

        void skipWs() {
            while (!eof()) {
                char c = peek();
                if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                    next();
                } else {
                    break;
                }
            }
        }

        IllegalArgumentException error(String message) {
            return new IllegalArgumentException("Ошибка JSON (" + line + ":" + col + "): " + message);
        }

        УзелДанных readValue(int depth) {
            if (depth > MAX_DEPTH) {
                throw error("Превышена максимальная глубина вложенности JSON");
            }
            if (eof()) {
                throw error("Ожидалось значение JSON");
            }
            char c = peek();
            return switch (c) {
                case '{' -> readObject(depth);
                case '[' -> readArray(depth);
                case '"' -> УзелДанных.из(readString());
                case 't' -> { expectLiteral("true"); yield УзелДанных.из(true); }
                case 'f' -> { expectLiteral("false"); yield УзелДанных.из(false); }
                case 'n' -> { expectLiteral("null"); yield УзелДанных.пусто(); }
                default -> {
                    if (c == '-' || (c >= '0' && c <= '9')) {
                        yield readNumber();
                    }
                    throw error("Неожиданный символ: '" + c + "'");
                }
            };
        }

        private void expectLiteral(String lit) {
            for (int i = 0; i < lit.length(); i++) {
                if (eof() || next() != lit.charAt(i)) {
                    throw error("Ожидался литерал '" + lit + "'");
                }
            }
        }

        private УзелДанных readObject(int depth) {
            next(); // '{'
            skipWs();
            УзелДанных obj = УзелДанных.объект();
            if (!eof() && peek() == '}') {
                next();
                return obj;
            }
            while (true) {
                skipWs();
                if (eof() || peek() != '"') {
                    throw error("Ожидался строковый ключ объекта");
                }
                String key = readString();
                skipWs();
                if (eof() || next() != ':') {
                    throw error("Ожидалось ':' после ключа объекта");
                }
                skipWs();
                obj.установить(key, readValue(depth + 1));
                skipWs();
                if (eof()) {
                    throw error("Незакрытый объект JSON");
                }
                char sep = next();
                if (sep == '}') {
                    return obj;
                }
                if (sep != ',') {
                    throw error("Ожидалась ',' или '}', получено '" + sep + "'");
                }
            }
        }

        private УзелДанных readArray(int depth) {
            next(); // '['
            skipWs();
            УзелДанных arr = УзелДанных.массив();
            if (!eof() && peek() == ']') {
                next();
                return arr;
            }
            while (true) {
                skipWs();
                arr.добавить(readValue(depth + 1));
                skipWs();
                if (eof()) {
                    throw error("Незакрытый массив JSON");
                }
                char sep = next();
                if (sep == ']') {
                    return arr;
                }
                if (sep != ',') {
                    throw error("Ожидалась ',' или ']', получено '" + sep + "'");
                }
            }
        }

        private String readString() {
            next(); // '"'
            StringBuilder sb = new StringBuilder();
            while (!eof()) {
                char c = next();
                if (c == '"') {
                    return sb.toString();
                }
                if (c < 0x20) {
                    throw error("Неэкранированный управляющий символ в строке");
                }
                if (c == '\\') {
                    if (eof()) throw error("Незавершённая escape-последовательность");
                    char esc = next();
                    switch (esc) {
                        case '"', '\\', '/' -> sb.append(esc);
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            int code = 0;
                            for (int i = 0; i < 4; i++) {
                                if (eof()) throw error("Короткая \\uXXXX последовательность");
                                int d = Character.digit(next(), 16);
                                if (d < 0) throw error("Некорректный hex-символ в \\uXXXX");
                                code = (code << 4) | d;
                            }
                            sb.append((char) code);
                        }
                        default -> throw error("Неизвестная escape-последовательность '\\" + esc + "'");
                    }
                } else {
                    sb.append(c);
                }
            }
            throw error("Незакрытая строка JSON");
        }

        private УзелДанных readNumber() {
            int start = pos;
            if (peek() == '-') next();
            if (eof()) throw error("Неполное число");
            if (peek() == '0') {
                next();
                if (!eof() && peek() >= '0' && peek() <= '9') {
                    throw error("Ведущий ноль в числе JSON запрещён");
                }
            } else if (peek() >= '1' && peek() <= '9') {
                while (!eof() && peek() >= '0' && peek() <= '9') next();
            } else {
                throw error("Ожидалась цифра в числе");
            }
            boolean isFloat = false;
            if (!eof() && peek() == '.') {
                isFloat = true;
                next();
                if (eof() || peek() < '0' || peek() > '9') {
                    throw error("Ожидалась цифра после десятичной точки");
                }
                while (!eof() && peek() >= '0' && peek() <= '9') next();
            }
            if (!eof() && (peek() == 'e' || peek() == 'E')) {
                isFloat = true;
                next();
                if (!eof() && (peek() == '+' || peek() == '-')) next();
                if (eof() || peek() < '0' || peek() > '9') {
                    throw error("Ожидалась цифра в показателе степени");
                }
                while (!eof() && peek() >= '0' && peek() <= '9') next();
            }
            String token = src.substring(start, pos);
            if (!isFloat) {
                try {
                    return УзелДанных.из(Long.parseLong(token));
                } catch (NumberFormatException overflow) {
                    return УзелДанных.из(Double.parseDouble(token));
                }
            }
            double val = Double.parseDouble(token);
            if (!Double.isFinite(val)) {
                throw error("Число вне диапазона double: " + token);
            }
            return УзелДанных.из(val);
        }
    }
}
