package иркут.графика.векторная;

import иркут.данные.ФорматXml;
import иркут.данные.ЭлементXml;
import иркут.рантайм.IrkutMetadata;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Векторный SVG-документ с конструктором фигур, безопасным XML-разбором и экспортом.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.графика.векторная")
public final class ДокументВектора {
    private double width;
    private double height;
    private double viewX;
    private double viewY;
    private double viewW;
    private double viewH;
    private boolean hasViewBox;
    private final List<ФигураВектора> shapes = new ArrayList<>();
    private final Map<String, ГрадиентВектора> gradients = new LinkedHashMap<>();
    private final Map<String, ФигураВектора> clipPaths = new LinkedHashMap<>();
    private final Map<String, Map<String, String>> cssClasses = new LinkedHashMap<>();

    public ДокументВектора(double ширина, double высота) {
        if (!Double.isFinite(ширина) || ширина <= 0 || !Double.isFinite(высота) || высота <= 0) {
            throw new IllegalArgumentException("Размеры SVG должны быть > 0");
        }
        this.width = ширина;
        this.height = высота;
        this.viewW = ширина;
        this.viewH = высота;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ДокументВектора создать(double ширина, double высота) {
        return new ДокументВектора(ширина, высота);
    }

    public double ширина() { return width; }
    public double высота() { return height; }
    public double область_х() { return viewX; }
    public double область_у() { return viewY; }
    public double область_ширина() { return hasViewBox ? viewW : width; }
    public double область_высота() { return hasViewBox ? viewH : height; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ДокументВектора область_вида(double x, double y, double ширина, double высота) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(ширина) || ширина <= 0
                || !Double.isFinite(высота) || высота <= 0) {
            throw new IllegalArgumentException("Некорректный viewBox SVG");
        }
        this.viewX = x;
        this.viewY = y;
        this.viewW = ширина;
        this.viewH = высота;
        this.hasViewBox = true;
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ДокументВектора добавить(ФигураВектора фигура) {
        shapes.add(Objects.requireNonNull(фигура, "фигура"));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<ФигураВектора> фигуры() {
        return List.copyOf(shapes);
    }

    public int количество() {
        return shapes.size();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ДокументВектора добавить_градиент(ГрадиентВектора градиент) {
        Objects.requireNonNull(градиент, "градиент");
        gradients.put(градиент.идентификатор(), градиент);
        return this;
    }

    public ГрадиентВектора градиент(String ид) {
        return gradients.get(Objects.requireNonNull(ид, "ид"));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<ГрадиентВектора> градиенты() {
        return List.copyOf(gradients.values());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ДокументВектора добавить_отсечение(String ид, ФигураВектора фигура) {
        if (Objects.requireNonNull(ид, "ид").isBlank()) throw new IllegalArgumentException("Идентификатор отсечения не может быть пустым");
        clipPaths.put(ид, Objects.requireNonNull(фигура, "фигура"));
        return this;
    }

    public ФигураВектора отсечение(String ид) {
        return clipPaths.get(Objects.requireNonNull(ид, "ид"));
    }

    Map<String, String> cssПравилаКласса(String класс) {
        return cssClasses.getOrDefault(класс, Map.of());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String в_текст() {
        ЭлементXml root = new ЭлементXml("svg");
        root.установить_атрибут("xmlns", "http://www.w3.org/2000/svg");
        root.установить_атрибут("width", ФигураВектора.num(width));
        root.установить_атрибут("height", ФигураВектора.num(height));
        if (hasViewBox) {
            root.установить_атрибут("viewBox",
                    ФигураВектора.num(viewX) + " " + ФигураВектора.num(viewY) + " "
                            + ФигураВектора.num(viewW) + " " + ФигураВектора.num(viewH));
        }
        if (!gradients.isEmpty() || !clipPaths.isEmpty()) {
            ЭлементXml defs = new ЭлементXml("defs");
            for (ГрадиентВектора g : gradients.values()) {
                defs.добавить(g.вXml());
            }
            for (var cp : clipPaths.entrySet()) {
                ЭлементXml cpEl = new ЭлементXml("clipPath");
                cpEl.установить_атрибут("id", cp.getKey());
                cpEl.добавить(toXml(cp.getValue()));
                defs.добавить(cpEl);
            }
            root.добавить(defs);
        }
        for (ФигураВектора s : shapes) {
            root.добавить(toXml(s));
        }
        return ФорматXml.записать(root);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void сохранить(Path путь) throws IOException {
        Objects.requireNonNull(путь, "путь");
        Path parent = путь.toAbsolutePath().normalize().getParent();
        if (parent != null) Files.createDirectories(parent);
        Files.writeString(путь, в_текст(), StandardCharsets.UTF_8);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ДокументВектора разобрать(String svg_текст) {
        Objects.requireNonNull(svg_текст, "svg_текст");
        ЭлементXml root = ФорматXml.разобрать(svg_текст);
        if (!"svg".equalsIgnoreCase(localTag(root.имя()))) {
            throw new IllegalArgumentException("Ожидался корневой тег <svg>, получено: " + root.имя());
        }
        double[] vb = parseViewBox(root.атрибут("viewBox", ""));
        double w = parseSize(root.атрибут("width", ""), vb != null ? vb[2] : 100.0);
        double h = parseSize(root.атрибут("height", ""), vb != null ? vb[3] : 100.0);
        ДокументВектора doc = new ДокументВектора(w, h);
        if (vb != null) {
            doc.область_вида(vb[0], vb[1], vb[2], vb[3]);
        }
        for (ЭлементXml child : root.дочерние()) {
            String tag = localTag(child.имя()).toLowerCase(java.util.Locale.ROOT);
            switch (tag) {
                case "defs" -> parseDefs(doc, child);
                case "lineargradient", "radialgradient" -> {
                    ГрадиентВектора g = ГрадиентВектора.изXml(child);
                    if (g != null) doc.добавить_градиент(g);
                }
                case "clippath" -> parseClipPath(doc, child);
                case "style" -> parseStyle(doc, child.текст());
                default -> {
                    ФигураВектора f = fromXml(child);
                    if (f != null) doc.добавить(f);
                }
            }
        }
        return doc;
    }

    private static ЭлементXml toXml(ФигураВектора f) {
        String tag = switch (f.вид()) {
            case ПРЯМОУГОЛЬНИК -> "rect";
            case КРУГ -> "circle";
            case ЭЛЛИПС -> "ellipse";
            case ЛИНИЯ -> "line";
            case МНОГОУГОЛЬНИК -> "polygon";
            case ПУТЬ -> "path";
            case ТЕКСТ -> "text";
            case ГРУППА -> "g";
        };
        ЭлементXml el = new ЭлементXml(tag);
        for (Map.Entry<String, String> e : f.атрибуты().entrySet()) {
            el.установить_атрибут(e.getKey(), e.getValue());
        }
        if (f.вид() == ВидФигуры.ТЕКСТ && !f.текст().isEmpty()) {
            el.текст(f.текст());
        }
        for (ФигураВектора child : f.дочерние()) {
            el.добавить(toXml(child));
        }
        return el;
    }

    private static ФигураВектора fromXml(ЭлементXml el) {
        String tag = localTag(el.имя()).toLowerCase(java.util.Locale.ROOT);
        ВидФигуры kind = switch (tag) {
            case "rect" -> ВидФигуры.ПРЯМОУГОЛЬНИК;
            case "circle" -> ВидФигуры.КРУГ;
            case "ellipse" -> ВидФигуры.ЭЛЛИПС;
            case "line" -> ВидФигуры.ЛИНИЯ;
            case "polygon", "polyline" -> ВидФигуры.МНОГОУГОЛЬНИК;
            case "path" -> ВидФигуры.ПУТЬ;
            case "text" -> ВидФигуры.ТЕКСТ;
            case "g" -> ВидФигуры.ГРУППА;
            default -> null;
        };
        if (kind == null) return null;
        ФигураВектора fig = new ФигураВектора(kind);
        for (Map.Entry<String, String> e : el.атрибуты().entrySet()) {
            fig.установить_атрибут(e.getKey(), e.getValue());
        }
        if (kind == ВидФигуры.ТЕКСТ) {
            fig.текст(el.текст());
        }
        for (ЭлементXml kid : el.дочерние()) {
            ФигураВектора child = fromXml(kid);
            if (child != null) fig.добавить(child);
        }
        return fig;
    }

    private static void parseDefs(ДокументВектора doc, ЭлементXml defs) {
        for (ЭлементXml kid : defs.дочерние()) {
            String tag = localTag(kid.имя()).toLowerCase(java.util.Locale.ROOT);
            if ("lineargradient".equals(tag) || "radialgradient".equals(tag)) {
                ГрадиентВектора g = ГрадиентВектора.изXml(kid);
                if (g != null) doc.добавить_градиент(g);
            } else if ("clippath".equals(tag)) {
                parseClipPath(doc, kid);
            } else if ("style".equals(tag)) {
                parseStyle(doc, kid.текст());
            }
        }
    }

    private static void parseClipPath(ДокументВектора doc, ЭлементXml cp) {
        String id = cp.атрибут("id", "");
        if (id.isBlank()) return;
        for (ЭлементXml kid : cp.дочерние()) {
            ФигураВектора f = fromXml(kid);
            if (f != null) {
                doc.добавить_отсечение(id, f);
                return;
            }
        }
    }

    private static final Pattern CSS_RULE = Pattern.compile("\\.([A-Za-z0-9_-]+)\\s*\\{([^}]*)\\}");

    private static void parseStyle(ДокументВектора doc, String css) {
        if (css == null || css.isBlank()) return;
        Matcher m = CSS_RULE.matcher(css);
        while (m.find()) {
            String clsName = m.group(1);
            String body = m.group(2);
            Map<String, String> props = new LinkedHashMap<>();
            for (String decl : body.split(";")) {
                int colon = decl.indexOf(':');
                if (colon > 0) {
                    String k = decl.substring(0, colon).trim().toLowerCase(java.util.Locale.ROOT);
                    String v = decl.substring(colon + 1).trim();
                    if (!k.isEmpty() && !v.isEmpty()) props.put(k, v);
                }
            }
            if (!props.isEmpty()) doc.cssClasses.put(clsName, props);
        }
    }

    private static String localTag(String raw) {
        int colon = raw.indexOf(':');
        return colon >= 0 ? raw.substring(colon + 1) : raw;
    }

    private static double parseSize(String s, double fallback) {
        if (s == null || s.isBlank()) return fallback;
        String clean = s.trim().toLowerCase(java.util.Locale.ROOT).replace("px", "");
        try {
            double v = Double.parseDouble(clean);
            return (Double.isFinite(v) && v > 0) ? v : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static double[] parseViewBox(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String[] parts = raw.trim().split("[\\s,]+");
        if (parts.length != 4) return null;
        try {
            double x = Double.parseDouble(parts[0]);
            double y = Double.parseDouble(parts[1]);
            double w = Double.parseDouble(parts[2]);
            double h = Double.parseDouble(parts[3]);
            return (Double.isFinite(x) && Double.isFinite(y) && w > 0 && h > 0)
                    ? new double[]{x, y, w, h}
                    : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
