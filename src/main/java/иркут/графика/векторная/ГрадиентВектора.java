package иркут.графика.векторная;

import иркут.данные.ЭлементXml;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.Градиент;
import иркут.цвета.Цвет;
import иркут.цвета.Цвета;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Описание векторного градиента SVG (&lt;linearGradient&gt; или &lt;radialGradient&gt;)
 * со списком цветовых остановок и режимом координат.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.графика.векторная")
public final class ГрадиентВектора {
    public record Стоп(double позиция, Цвет цвет) {}

    private final String ид;
    private final boolean радиальный;
    private final double x1, y1, x2, y2, радиус;
    private boolean отОбъекта = true;
    private final List<Стоп> стопы = new ArrayList<>();

    private ГрадиентВектора(String ид, boolean радиальный, double x1, double y1, double x2, double y2, double радиус) {
        if (ид == null || ид.isBlank()) throw new IllegalArgumentException("Идентификатор градиента не может быть пустым");
        this.ид = ид;
        this.радиальный = радиальный;
        this.x1 = x1;
        this.y1 = y1;
        this.x2 = x2;
        this.y2 = y2;
        this.радиус = радиус;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ГрадиентВектора линейный(String ид, double x1, double y1, double x2, double y2) {
        return new ГрадиентВектора(ид, false, x1, y1, x2, y2, 0.0);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ГрадиентВектора радиальный(String ид, double cx, double cy, double радиус) {
        if (!Double.isFinite(радиус) || радиус <= 0) throw new IllegalArgumentException("Радиус градиента > 0");
        return new ГрадиентВектора(ид, true, cx, cy, cx, cy, радиус);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ГрадиентВектора добавить_стоп(double позиция, Цвет цвет) {
        if (!Double.isFinite(позиция) || позиция < 0.0 || позиция > 1.0) {
            throw new IllegalArgumentException("Позиция стопа градиента [0, 1]");
        }
        Objects.requireNonNull(цвет, "цвет");
        стопы.removeIf(s -> Math.abs(s.позиция - позиция) < 1e-9);
        стопы.add(new Стоп(позиция, цвет));
        стопы.sort(Comparator.comparingDouble(Стоп::позиция));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ГрадиентВектора от_объекта(boolean значение) {
        this.отОбъекта = значение;
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String идентификатор() { return ид; }
    public boolean радиальный() { return радиальный; }
    public boolean от_объекта() { return отОбъекта; }
    public double начало_горизонталь() { return x1; }
    public double начало_вертикаль() { return y1; }
    public double конец_горизонталь() { return x2; }
    public double конец_вертикаль() { return y2; }
    public double радиус() { return радиус; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<Стоп> стопы() { return List.copyOf(стопы); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Градиент в_градиент() {
        if (стопы.isEmpty()) return Градиент.между(Цвета.ЧЁРНЫЙ, Цвета.БЕЛЫЙ);
        if (стопы.size() == 1) return Градиент.между(стопы.get(0).цвет(), стопы.get(0).цвет());
        List<Double> pts = new ArrayList<>(стопы.size());
        List<Цвет> cols = new ArrayList<>(стопы.size());
        for (int i = 0; i < стопы.size(); i++) {
            double pos = стопы.get(i).позиция();
            if (i == 0 && pos > 0.0) { pts.add(0.0); cols.add(стопы.get(0).цвет()); }
            pts.add(pos);
            cols.add(стопы.get(i).цвет());
            if (i == стопы.size() - 1 && pos < 1.0) { pts.add(1.0); cols.add(стопы.get(i).цвет()); }
        }
        return Градиент.из_точек(pts, cols);
    }

    ЭлементXml вXml() {
        ЭлементXml el = new ЭлементXml(радиальный ? "radialGradient" : "linearGradient");
        el.установить_атрибут("id", ид);
        el.установить_атрибут("gradientUnits", отОбъекта ? "objectBoundingBox" : "userSpaceOnUse");
        if (радиальный) {
            el.установить_атрибут("cx", formatCoord(x1));
            el.установить_атрибут("cy", formatCoord(y1));
            el.установить_атрибут("r", formatCoord(радиус));
        } else {
            el.установить_атрибут("x1", formatCoord(x1));
            el.установить_атрибут("y1", formatCoord(y1));
            el.установить_атрибут("x2", formatCoord(x2));
            el.установить_атрибут("y2", formatCoord(y2));
        }
        for (Стоп st : стопы) {
            ЭлементXml s = new ЭлементXml("stop");
            s.установить_атрибут("offset", Math.round(st.позиция() * 100.0) + "%");
            s.установить_атрибут("stop-color", st.цвет().в_hex_rgb());
            if (st.цвет().альфа() < 255) {
                s.установить_атрибут("stop-opacity", ФигураВектора.num(st.цвет().альфа() / 255.0));
            }
            el.добавить(s);
        }
        return el;
    }

    private String formatCoord(double v) {
        return отОбъекта ? Math.round(v * 100.0) + "%" : ФигураВектора.num(v);
    }

    static ГрадиентВектора изXml(ЭлементXml el) {
        String id = el.атрибут("id", "");
        if (id.isBlank()) return null;
        String units = el.атрибут("gradientUnits", "objectBoundingBox").trim();
        boolean bbox = !"userSpaceOnUse".equalsIgnoreCase(units);
        String tag = el.имя();
        boolean isRadial = tag.toLowerCase(java.util.Locale.ROOT).endsWith("radialgradient");
        ГрадиентВектора g;
        if (isRadial) {
            double cx = parseOffsetOrNum(el.атрибут("cx", "0.5"), 0.5);
            double cy = parseOffsetOrNum(el.атрибут("cy", "0.5"), 0.5);
            double r = parseOffsetOrNum(el.атрибут("r", "0.5"), 0.5);
            g = радиальный(id, cx, cy, Math.max(1e-6, r));
        } else {
            double x1 = parseOffsetOrNum(el.атрибут("x1", "0"), 0.0);
            double y1 = parseOffsetOrNum(el.атрибут("y1", "0"), 0.0);
            double x2 = parseOffsetOrNum(el.атрибут("x2", "1"), 1.0);
            double y2 = parseOffsetOrNum(el.атрибут("y2", "0"), 0.0);
            g = линейный(id, x1, y1, x2, y2);
        }
        g.от_объекта(bbox);
        for (ЭлементXml child : el.дочерние()) {
            if (child.имя().toLowerCase(java.util.Locale.ROOT).endsWith("stop")) {
                double off = Math.max(0.0, Math.min(1.0, parseOffsetOrNum(child.атрибут("offset", "0"), 0.0)));
                Цвет c = РендерерВектора.parseColor(child.атрибут("stop-color", "#000000"));
                if (c == null) c = Цвета.ПРОЗРАЧНЫЙ;
                String opStr = child.атрибут("stop-opacity", "");
                if (!opStr.isBlank()) {
                    try {
                        double op = Math.max(0.0, Math.min(1.0, Double.parseDouble(opStr.trim())));
                        c = c.с_альфой((int) Math.round(c.альфа() * op));
                    } catch (NumberFormatException ignored) {}
                }
                g.добавить_стоп(off, c);
            }
        }
        return g;
    }

    private static double parseOffsetOrNum(String s, double def) {
        if (s == null || s.isBlank()) return def;
        String t = s.trim();
        try {
            if (t.endsWith("%")) return Double.parseDouble(t.substring(0, t.length() - 1).trim()) / 100.0;
            return Double.parseDouble(t);
        } catch (NumberFormatException e) {
            return def;
        }
    }
}
