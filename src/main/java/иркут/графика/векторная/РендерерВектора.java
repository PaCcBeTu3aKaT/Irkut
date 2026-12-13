package иркут.графика.векторная;

import иркут.графика.Кисть;
import иркут.графика.Перо;
import иркут.графика.Путь;
import иркут.графика.Фигуры;
import иркут.графика.Холст;
import иркут.графика.Шрифт;
import иркут.изображения.Изображение;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.Цвет;
import иркут.цвета.Цвета;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Программный растеризатор векторных {@link ДокументВектора} на {@link Холст} и в {@link Изображение}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.графика.векторная")
public final class РендерерВектора {
    private static final Pattern TRANSFORM_FN = Pattern.compile("([a-zA-Z]+)\\(([^)]*)\\)");
    

    private РендерерВектора() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static Изображение растеризовать(ДокументВектора документ) {
        Objects.requireNonNull(документ, "документ");
        int w = Math.max(1, (int) Math.ceil(документ.ширина()));
        int h = Math.max(1, (int) Math.ceil(документ.высота()));
        return растеризовать(документ, w, h);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static Изображение растеризовать(ДокументВектора документ, int ширина, int высота) {
        Objects.requireNonNull(документ, "документ");
        Изображение img = Изображение.создать(ширина, высота, Цвета.ПРОЗРАЧНЫЙ);
        try (Холст canvas = Холст.для_изображения(img)) {
            отрисовать(документ, canvas, 0.0, 0.0, ширина, высота);
        }
        return img;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static void отрисовать(ДокументВектора документ, Холст холст, double x, double y, double ширина, double высота) {
        Objects.requireNonNull(документ, "документ");
        Objects.requireNonNull(холст, "холст");
        if (!(ширина > 0) || !(высота > 0)) {
            throw new IllegalArgumentException("Область отрисовки SVG > 0");
        }
        холст.сохранить();
        try {
            холст.перенос(x, y);
            double sx = ширина / документ.область_ширина();
            double sy = высота / документ.область_высота();
            холст.масштаб(sx, sy);
            холст.перенос(-документ.область_х(), -документ.область_у());

            Цвет defaultFill = Цвета.ЧЁРНЫЙ;
            Цвет defaultStroke = null;
            for (ФигураВектора fig : документ.фигуры()) {
                renderNode(документ, fig, холст, defaultFill, defaultStroke, 1.0, 1.0);
            }
        } finally {
            холст.восстановить();
        }
    }

    private static Map<String, String> mergedAttrs(ДокументВектора doc, ФигураВектора fig) {
        Map<String, String> raw = fig.атрибуты();
        String cls = raw.get("class");
        if (cls == null || cls.isBlank()) return raw;
        Map<String, String> out = new LinkedHashMap<>();
        for (String token : cls.trim().split("\\s+")) {
            out.putAll(doc.cssПравилаКласса(token));
        }
        out.putAll(raw);
        return out;
    }

    private static String extractUrlRef(String val) {
        if (val == null) return null;
        String s = val.trim();
        if (s.startsWith("url(#") && s.endsWith(")")) {
            return s.substring(5, s.length() - 1).trim();
        }
        return null;
    }

    private static Путь toGeometryPath(ФигураВектора fig, Map<String, String> attrs) {
        return switch (fig.вид()) {
            case ПРЯМОУГОЛЬНИК -> {
                double rx = parseDouble(attrs.get("x"), 0.0);
                double ry = parseDouble(attrs.get("y"), 0.0);
                double rw = parseDouble(attrs.get("width"), 0.0);
                double rh = parseDouble(attrs.get("height"), 0.0);
                double rCorner = parseDouble(attrs.get("rx"), parseDouble(attrs.get("ry"), 0.0));
                yield (rw > 0 && rh > 0) ? (rCorner > 0 ? Фигуры.скруглённый(rx, ry, rw, rh, rCorner) : Фигуры.прямоугольник(rx, ry, rw, rh)) : null;
            }
            case КРУГ -> {
                double cx = parseDouble(attrs.get("cx"), 0.0);
                double cy = parseDouble(attrs.get("cy"), 0.0);
                double r = parseDouble(attrs.get("r"), 0.0);
                yield r > 0 ? Фигуры.окружность(cx, cy, r) : null;
            }
            case ЭЛЛИПС -> {
                double cx = parseDouble(attrs.get("cx"), 0.0);
                double cy = parseDouble(attrs.get("cy"), 0.0);
                double rx = parseDouble(attrs.get("rx"), 0.0);
                double ry = parseDouble(attrs.get("ry"), 0.0);
                yield (rx > 0 && ry > 0) ? Фигуры.эллипс(cx - rx, cy - ry, 2.0 * rx, 2.0 * ry) : null;
            }
            case МНОГОУГОЛЬНИК -> {
                double[] pts = parsePoints(attrs.get("points"));
                yield pts.length >= 6 ? Фигуры.многоугольник(pts, true) : null;
            }
            case ПУТЬ -> {
                String d = attrs.get("d");
                yield (d != null && !d.isBlank()) ? parsePath(d) : null;
            }
            default -> null;
        };
    }

    private static double[] boundsOf(ФигураВектора fig, Map<String, String> attrs) {
        return switch (fig.вид()) {
            case ПРЯМОУГОЛЬНИК -> new double[] {
                    parseDouble(attrs.get("x"), 0.0), parseDouble(attrs.get("y"), 0.0),
                    Math.max(1e-6, parseDouble(attrs.get("width"), 1.0)), Math.max(1e-6, parseDouble(attrs.get("height"), 1.0))
            };
            case КРУГ -> {
                double cx = parseDouble(attrs.get("cx"), 0.0), cy = parseDouble(attrs.get("cy"), 0.0), r = Math.max(1e-6, parseDouble(attrs.get("r"), 1.0));
                yield new double[] {cx - r, cy - r, 2.0 * r, 2.0 * r};
            }
            case ЭЛЛИПС -> {
                double cx = parseDouble(attrs.get("cx"), 0.0), cy = parseDouble(attrs.get("cy"), 0.0);
                double rx = Math.max(1e-6, parseDouble(attrs.get("rx"), 1.0)), ry = Math.max(1e-6, parseDouble(attrs.get("ry"), 1.0));
                yield new double[] {cx - rx, cy - ry, 2.0 * rx, 2.0 * ry};
            }
            case МНОГОУГОЛЬНИК -> {
                double[] pts = parsePoints(attrs.get("points"));
                if (pts.length < 2) yield new double[] {0, 0, 1, 1};
                double minX = pts[0], minY = pts[1], maxX = pts[0], maxY = pts[1];
                for (int i = 2; i + 1 < pts.length; i += 2) {
                    minX = Math.min(minX, pts[i]); maxX = Math.max(maxX, pts[i]);
                    minY = Math.min(minY, pts[i + 1]); maxY = Math.max(maxY, pts[i + 1]);
                }
                yield new double[] {minX, minY, Math.max(1e-6, maxX - minX), Math.max(1e-6, maxY - minY)};
            }
            default -> new double[] {0, 0, 100, 100};
        };
    }

    private static void renderNode(
            ДокументВектора doc, ФигураВектора fig, Холст canvas,
            Цвет inheritedFill, Цвет inheritedStroke, double inheritedStrokeW, double inheritedOpacity) {
        canvas.сохранить();
        try {
            Map<String, String> attrs = mergedAttrs(doc, fig);
            String clipId = extractUrlRef(attrs.get("clip-path"));
            if (clipId != null) {
                ФигураВектора clipFig = doc.отсечение(clipId);
                if (clipFig != null) {
                    Путь clipPath = toGeometryPath(clipFig, clipFig.атрибуты());
                    if (clipPath != null) canvas.отсечение(clipPath);
                }
            }
            String tr = attrs.get("transform");
            if (tr != null && !tr.isBlank()) {
                applyTransform(canvas, tr);
            }

            double opacity = inheritedOpacity * clamp01(parseDouble(attrs.get("opacity"), 1.0));
            String rawFill = attrs.get("fill");
            String gradId = extractUrlRef(rawFill);
            ГрадиентВектора gradDef = gradId != null ? doc.градиент(gradId) : null;
            Цвет fill = gradDef != null ? null : (attrs.containsKey("fill") ? parseColor(rawFill) : inheritedFill);
            Цвет stroke = attrs.containsKey("stroke") ? parseColor(attrs.get("stroke")) : inheritedStroke;
            double strokeW = attrs.containsKey("stroke-width") ? Math.max(0.0, parseDouble(attrs.get("stroke-width"), inheritedStrokeW)) : inheritedStrokeW;

            if (fill != null && attrs.containsKey("fill-opacity")) {
                fill = fill.с_альфой((int) Math.round(fill.альфа() * clamp01(parseDouble(attrs.get("fill-opacity"), 1.0))));
            }
            if (stroke != null && attrs.containsKey("stroke-opacity")) {
                stroke = stroke.с_альфой((int) Math.round(stroke.альфа() * clamp01(parseDouble(attrs.get("stroke-opacity"), 1.0))));
            }
            if (opacity < 1.0) {
                if (fill != null) fill = fill.с_альфой((int) Math.round(fill.альфа() * opacity));
                if (stroke != null) stroke = stroke.с_альфой((int) Math.round(stroke.альфа() * opacity));
            }

            switch (fig.вид()) {
                case ГРУППА -> {
                    for (ФигураВектора child : fig.дочерние()) {
                        renderNode(doc, child, canvas, fill, stroke, strokeW, 1.0);
                    }
                }
                case ПРЯМОУГОЛЬНИК, КРУГ, ЭЛЛИПС, МНОГОУГОЛЬНИК, ПУТЬ -> {
                    Путь p = toGeometryPath(fig, attrs);
                    if (p != null) {
                        p.чётность("evenodd".equals(attrs.get("fill-rule")));
                        Кисть brush = gradDef != null ? buildGradientBrush(gradDef, fig.вид()==ВидФигуры.ПУТЬ ? p.границы() : boundsOf(fig, attrs))
                                : (fill != null && fill.альфа() > 0 ? Кисть.сплошная(fill) : null);
                        paintPathWithBrush(canvas, p, brush, stroke, strokeW);
                    }
                }
                case ЛИНИЯ -> {
                    double x1 = parseDouble(attrs.get("x1"), 0.0);
                    double y1 = parseDouble(attrs.get("y1"), 0.0);
                    double x2 = parseDouble(attrs.get("x2"), 0.0);
                    double y2 = parseDouble(attrs.get("y2"), 0.0);
                    if (stroke != null && strokeW > 0) {
                        canvas.линия(x1, y1, x2, y2, stroke, strokeW);
                    }
                }
                case ТЕКСТ -> {
                    if (!fig.текст().isEmpty() && fill != null) {
                        double tx = parseDouble(attrs.get("x"), 0.0);
                        double ty = parseDouble(attrs.get("y"), 16.0);
                        double fontSize = Math.max(1.0, parseDouble(attrs.get("font-size"), 14.0));
                        canvas.текст(fig.текст(), tx, ty, Шрифт.без_засечек(fontSize), fill);
                    }
                }
            }
        } finally {
            canvas.восстановить();
        }
    }

    private static Кисть buildGradientBrush(ГрадиентВектора g, double[] bounds) {
        иркут.цвета.Градиент cg = g.в_градиент();
        double bx = g.от_объекта() ? bounds[0] : 0.0;
        double by = g.от_объекта() ? bounds[1] : 0.0;
        double bw = g.от_объекта() ? bounds[2] : 1.0;
        double bh = g.от_объекта() ? bounds[3] : 1.0;
        if (g.радиальный()) {
            double cx = bx + g.начало_горизонталь() * bw;
            double cy = by + g.начало_вертикаль() * bh;
            double r = Math.max(1e-3, g.радиус() * Math.max(bw, bh));
            return Кисть.радиальная(cx, cy, r, cg);
        }
        double x1 = bx + g.начало_горизонталь() * bw;
        double y1 = by + g.начало_вертикаль() * bh;
        double x2 = bx + g.конец_горизонталь() * bw;
        double y2 = by + g.конец_вертикаль() * bh;
        if (Math.hypot(x2 - x1, y2 - y1) < 1e-6) x2 = x1 + 1.0;
        return Кисть.линейная(x1, y1, x2, y2, cg);
    }

    private static void paintPathWithBrush(Холст canvas, Путь path, Кисть fillBrush, Цвет stroke, double strokeW) {
        if (fillBrush != null) {
            canvas.заливка(path, fillBrush);
        }
        if (stroke != null && stroke.альфа() > 0 && strokeW > 0) {
            canvas.контур(path, new Перо(stroke, strokeW));
        }
    }

    private static void applyTransform(Холст canvas, String transform) {
        Matcher m = TRANSFORM_FN.matcher(transform);
        while (m.find()) {
            String fn = m.group(1).toLowerCase(Locale.ROOT);
            String[] nums = m.group(2).trim().isEmpty() ? new String[0] : m.group(2).trim().split("[\\s,]+");
            switch (fn) {
                case "translate" -> {
                    double dx = nums.length >= 1 ? parseDouble(nums[0], 0.0) : 0.0;
                    double dy = nums.length >= 2 ? parseDouble(nums[1], 0.0) : 0.0;
                    canvas.перенос(dx, dy);
                }
                case "scale" -> {
                    double sx = nums.length >= 1 ? parseDouble(nums[0], 1.0) : 1.0;
                    double sy = nums.length >= 2 ? parseDouble(nums[1], sx) : sx;
                    if (sx != 0.0 && sy != 0.0) canvas.масштаб(sx, sy);
                }
                case "rotate" -> {
                    double deg = nums.length >= 1 ? parseDouble(nums[0], 0.0) : 0.0;
                    if (nums.length >= 3) {
                        double cx = parseDouble(nums[1], 0.0);
                        double cy = parseDouble(nums[2], 0.0);
                        canvas.перенос(cx, cy);
                        canvas.поворот(deg);
                        canvas.перенос(-cx, -cy);
                    } else {
                        canvas.поворот(deg);
                    }
                }
                case "matrix" -> {if(nums.length!=6)throw new IllegalArgumentException("SVG matrix: 6 коэффициентов");double[] a=new double[6];for(int i=0;i<6;i++)a[i]=Double.parseDouble(nums[i]);canvas.преобразование(new иркут.графика.МатрицаПреобразования2D(a[0],a[1],a[2],a[3],a[4],a[5]));}
                case "skewx", "skewy" -> {if(nums.length!=1)throw new IllegalArgumentException("SVG skew: 1 угол");double v=Math.tan(Math.toRadians(Double.parseDouble(nums[0])%360));canvas.преобразование(new иркут.графика.МатрицаПреобразования2D(1,fn.equals("skewy")?v:0,fn.equals("skewx")?v:0,1,0,0));}
                default -> {}
            }
        }
    }

    private static double[] parsePoints(String raw) {
        if (raw == null || raw.isBlank()) return new double[0];
        String[] toks = raw.trim().split("[\\s,]+");
        int even = toks.length & ~1;
        double[] coords = new double[even];
        for (int i = 0; i < even; i++) {
            coords[i] = parseDouble(toks[i], 0.0);
        }
        return coords;
    }

    private static Путь parsePath(String d) { return КонтурSvg.разобрать(d); }

    private static double parseDouble(String s, double fallback) {
        if (s == null || s.isBlank()) return fallback;
        try {
            double v = Double.parseDouble(s.trim());
            return Double.isFinite(v) ? v : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    static Цвет parseColor(String raw) {
        if (raw == null) return null;
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.isEmpty() || "none".equals(s) || "transparent".equals(s)) return null;
        if (s.startsWith("#")) {
            return Цвет.из_hex(s);
        }
        if (s.startsWith("rgb(") && s.endsWith(")")) {
            String[] p = s.substring(4, s.length() - 1).split(",");
            if (p.length == 3) {
                return Цвет.из_rgb(Integer.parseInt(p[0].trim()), Integer.parseInt(p[1].trim()), Integer.parseInt(p[2].trim()));
            }
        }
        return switch (s) {
            case "black" -> Цвета.ЧЁРНЫЙ;
            case "white" -> Цвета.БЕЛЫЙ;
            case "red" -> Цвета.КРАСНЫЙ;
            case "green" -> Цвета.ЗЕЛЁНЫЙ;
            case "lime" -> Цвет.из_rgb(0, 255, 0);
            case "blue" -> Цвета.СИНИЙ;
            case "yellow" -> Цвета.ЖЁЛТЫЙ;
            case "cyan" -> Цвет.из_rgb(0, 255, 255);
            case "magenta" -> Цвет.из_rgb(255, 0, 255);
            case "gray", "grey" -> Цвета.СЕРЫЙ;
            case "orange" -> Цвет.из_rgb(255, 165, 0);
            default -> Цвета.ЧЁРНЫЙ;
        };
    }
}
