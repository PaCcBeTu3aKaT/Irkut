package иркут.графика.векторная;

import иркут.рантайм.IrkutMetadata;
import иркут.цвета.Цвет;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Узел векторной фигуры или группы SVG с геометрическими атрибутами, заливкой, контуром и прозрачностью.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.графика.векторная")
public final class ФигураВектора {
    private final ВидФигуры kind;
    private final Map<String, String> attrs = new LinkedHashMap<>();
    private final List<ФигураВектора> children = new ArrayList<>();
    private String text = "";

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public ФигураВектора(ВидФигуры вид) {
        this.kind = Objects.requireNonNull(вид, "вид");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ФигураВектора прямоугольник(double x, double y, double ширина, double высота) {
        if (ширина < 0 || высота < 0) throw new IllegalArgumentException("Отрицательный размер прямоугольника");
        return new ФигураВектора(ВидФигуры.ПРЯМОУГОЛЬНИК)
                .установить_атрибут("x", num(x)).установить_атрибут("y", num(y))
                .установить_атрибут("width", num(ширина)).установить_атрибут("height", num(высота));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ФигураВектора круг(double cx, double cy, double r) {
        if (r < 0) throw new IllegalArgumentException("Отрицательный радиус");
        return new ФигураВектора(ВидФигуры.КРУГ)
                .установить_атрибут("cx", num(cx)).установить_атрибут("cy", num(cy)).установить_атрибут("r", num(r));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ФигураВектора эллипс(double cx, double cy, double rx, double ry) {
        if (rx < 0 || ry < 0) throw new IllegalArgumentException("Отрицательный радиус эллипса");
        return new ФигураВектора(ВидФигуры.ЭЛЛИПС)
                .установить_атрибут("cx", num(cx)).установить_атрибут("cy", num(cy))
                .установить_атрибут("rx", num(rx)).установить_атрибут("ry", num(ry));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ФигураВектора линия(double x1, double y1, double x2, double y2) {
        return new ФигураВектора(ВидФигуры.ЛИНИЯ)
                .установить_атрибут("x1", num(x1)).установить_атрибут("y1", num(y1))
                .установить_атрибут("x2", num(x2)).установить_атрибут("y2", num(y2));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ФигураВектора многоугольник(double[] координаты) {
        Objects.requireNonNull(координаты, "координаты");
        if (координаты.length < 4 || координаты.length % 2 != 0) {
            throw new IllegalArgumentException("Чётное число координат >= 4");
        }
        StringBuilder pts = new StringBuilder();
        for (int i = 0; i < координаты.length; i += 2) {
            if (i > 0) pts.append(' ');
            pts.append(num(координаты[i])).append(',').append(num(координаты[i + 1]));
        }
        return new ФигураВектора(ВидФигуры.МНОГОУГОЛЬНИК).установить_атрибут("points", pts.toString());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ФигураВектора путь(String команды) {
        Objects.requireNonNull(команды, "команды");
        return new ФигураВектора(ВидФигуры.ПУТЬ).установить_атрибут("d", команды);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ФигураВектора текст(double x, double y, String содержимое) {
        Objects.requireNonNull(содержимое, "содержимое");
        ФигураВектора f = new ФигураВектора(ВидФигуры.ТЕКСТ)
                .установить_атрибут("x", num(x)).установить_атрибут("y", num(y));
        f.text = содержимое;
        return f;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ФигураВектора группа() {
        return new ФигураВектора(ВидФигуры.ГРУППА);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ВидФигуры вид() { return kind; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String текст() { return text; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ФигураВектора текст(String текст) {
        this.text = Objects.requireNonNull(текст, "текст");
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ФигураВектора установить_атрибут(String имя, String значение) {
        attrs.put(Objects.requireNonNull(имя, "имя"), Objects.requireNonNull(значение, "значение"));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public String атрибут(String имя, String по_умолчанию) {
        Objects.requireNonNull(по_умолчанию, "по_умолчанию");
        return attrs.getOrDefault(Objects.requireNonNull(имя, "имя"), по_умолчанию);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Map<String, String> атрибуты() {
        return Map.copyOf(attrs);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ФигураВектора заливка(Цвет цвет) {
        Objects.requireNonNull(цвет, "цвет");
        return установить_атрибут("fill", цвет.в_hex_rgb());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ФигураВектора заливка_градиентом(String градиентИд) {
        if (Objects.requireNonNull(градиентИд, "градиентИд").isBlank()) {
            throw new IllegalArgumentException("Идентификатор градиента не может быть пустым");
        }
        return установить_атрибут("fill", "url(#" + градиентИд + ")");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ФигураВектора отсечение(String идОтсечения) {
        if (Objects.requireNonNull(идОтсечения, "идОтсечения").isBlank()) {
            throw new IllegalArgumentException("Идентификатор отсечения не может быть пустым");
        }
        return установить_атрибут("clip-path", "url(#" + идОтсечения + ")");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ФигураВектора идентификатор(String ид) {
        if (Objects.requireNonNull(ид, "ид").isBlank()) throw new IllegalArgumentException("Пустой id");
        return установить_атрибут("id", ид);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ФигураВектора класс_стиля(String имяКласса) {
        return установить_атрибут("class", Objects.requireNonNull(имяКласса, "имяКласса"));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ФигураВектора без_заливки() {
        return установить_атрибут("fill", "none");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ФигураВектора контур(Цвет цвет, double ширина) {
        Objects.requireNonNull(цвет, "цвет");
        if (!Double.isFinite(ширина) || ширина < 0) throw new IllegalArgumentException("Ширина контура >= 0");
        return установить_атрибут("stroke", цвет.в_hex_rgb()).установить_атрибут("stroke-width", num(ширина));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ФигураВектора прозрачность(double доля) {
        if (!Double.isFinite(доля) || доля < 0.0 || доля > 1.0) throw new IllegalArgumentException("Прозрачность [0, 1]");
        return установить_атрибут("opacity", num(доля));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ФигураВектора перенос(double dx, double dy) {
        return установить_атрибут("transform", "translate(" + num(dx) + " " + num(dy) + ")");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ФигураВектора добавить(ФигураВектора дочерняя) {
        children.add(Objects.requireNonNull(дочерняя, "дочерняя"));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<ФигураВектора> дочерние() {
        return List.copyOf(children);
    }

    static String num(double v) {
        if (!Double.isFinite(v)) throw new IllegalArgumentException("Неконечное значение: " + v);
        if (Math.abs(v - Math.rint(v)) < 1e-9) return Long.toString(Math.round(v));
        return String.format(Locale.ROOT, "%.4f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }
}
