package иркут.анимация.скелетная;

import иркут.графика.Кисть;
import иркут.графика.Фигуры;
import иркут.графика.Холст;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.Цвет;
import иркут.цвета.Цвета;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Иерархический 2D-скелет с прямой и двухкостной обратной кинематикой (IK). */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.анимация.скелетная")
public final class Скелет {
    private final Map<String, КостьСкелета> кости = new LinkedHashMap<>();
    private final List<КостьСкелета> порядокОбхода;
    private final Map<String, ПозаКости> позы = new LinkedHashMap<>();
    private final Map<String, double[]> мировыеМатрицы = new LinkedHashMap<>();

    private double кореньX;
    private double кореньY;
    private boolean грязный = true;

    private Скелет(List<КостьСкелета> список) {
        if (список == null || список.isEmpty()) throw new IllegalArgumentException("Скелет должен содержать хотя бы одну кость");
        for (КостьСкелета b : список) {
            Objects.requireNonNull(b, "кость");
            if (кости.put(b.имя(), b) != null) throw new IllegalArgumentException("Дублирующееся имя кости: " + b.имя());
        }
        for (КостьСкелета b : список) {
            if (b.есть_родитель() && !кости.containsKey(b.родитель())) {
                throw new IllegalArgumentException("Неизвестный родитель '" + b.родитель() + "' для кости " + b.имя());
            }
        }
        this.порядокОбхода = topologicalSort(список);
        for (КостьСкелета b : порядокОбхода) {
            позы.put(b.имя(), ПозаКости.покой());
        }
    }

    private static List<КостьСкелета> topologicalSort(List<КостьСкелета> список) {
        Map<String, List<КостьСкелета>> children = new LinkedHashMap<>();
        var queue = new ArrayDeque<КостьСкелета>();
        for (КостьСкелета b : список) {
            if (!b.есть_родитель()) queue.add(b);
            else children.computeIfAbsent(b.родитель(), k -> new ArrayList<>()).add(b);
        }
        List<КостьСкелета> ordered = new ArrayList<>(список.size());
        while (!queue.isEmpty()) {
            КостьСкелета cur = queue.removeFirst();
            ordered.add(cur);
            for (КостьСкелета ch : children.getOrDefault(cur.имя(), List.of())) {
                queue.addLast(ch);
            }
        }
        if (ordered.size() != список.size()) {
            throw new IllegalArgumentException("Обнаружен цикл в иерархии костей скелета");
        }
        return List.copyOf(ordered);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static Скелет создать(List<КостьСкелета> кости) {
        return new Скелет(кости);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static Скелет из_костей(КостьСкелета... кости) {
        Objects.requireNonNull(кости, "кости");
        return new Скелет(List.of(кости));
    }

    public void переместить_корень(double x, double y) {
        if (!Double.isFinite(x) || !Double.isFinite(y)) throw new IllegalArgumentException("Координаты корня должны быть конечными");
        this.кореньX = x;
        this.кореньY = y;
        this.грязный = true;
    }

    public double корень_горизонталь() { return кореньX; }
    public double корень_вертикаль() { return кореньY; }
    public int количество_костей() { return порядокОбхода.size(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<String> имена_костей() {
        return порядокОбхода.stream().map(КостьСкелета::имя).toList();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public КостьСкелета кость(String имя) {
        КостьСкелета b = кости.get(Objects.requireNonNull(имя, "имя"));
        if (b == null) throw new IllegalArgumentException("Неизвестная кость: " + имя);
        return b;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ПозаКости поза_кости(String имя) {
        кость(имя);
        return позы.get(имя);
    }

    public void установить_позу(String имя, ПозаКости поза) {
        кость(имя);
        позы.put(имя, Objects.requireNonNull(поза, "поза"));
        грязный = true;
    }

    public void применить_позы(Map<String, ПозаКости> новыеПозы) {
        Objects.requireNonNull(новыеПозы, "новыеПозы");
        for (var e : новыеПозы.entrySet()) {
            if (кости.containsKey(e.getKey()) && e.getValue() != null) {
                позы.put(e.getKey(), e.getValue());
            }
        }
        грязный = true;
    }

    public void сбросить_позы() {
        for (String name : кости.keySet()) {
            позы.put(name, ПозаКости.покой());
        }
        грязный = true;
    }

    private void ensureUpdated() {
        if (!грязный) return;
        for (КостьСкелета b : порядокОбхода) {
            ПозаКости p = позы.get(b.имя());
            double tx = b.базовая_горизонталь() + p.горизонтальное_смещение();
            double ty = b.базовая_вертикаль() + p.вертикальное_смещение();
            double rad = Math.toRadians(b.базовый_угол() + p.угол_градусы());
            double sx = b.горизонтальный_масштаб() * p.горизонтальный_масштаб();
            double sy = b.вертикальный_масштаб() * p.вертикальный_масштаб();
            double cos = Math.cos(rad), sin = Math.sin(rad);
            double[] local = {cos * sx, -sin * sy, tx, sin * sx, cos * sy, ty};
            double[] parentM = b.есть_родитель()
                    ? мировыеМатрицы.get(b.родитель())
                    : new double[] {1, 0, кореньX, 0, 1, кореньY};
            мировыеМатрицы.put(b.имя(), mul(parentM, local));
        }
        грязный = false;
    }

    private static double[] mul(double[] a, double[] b) {
        return new double[] {
                a[0] * b[0] + a[1] * b[3],
                a[0] * b[1] + a[1] * b[4],
                a[0] * b[2] + a[1] * b[5] + a[2],
                a[3] * b[0] + a[4] * b[3],
                a[3] * b[1] + a[4] * b[4],
                a[3] * b[2] + a[4] * b[5] + a[5]
        };
    }

    private static double[] transformPoint(double[] m, double x, double y) {
        return new double[] {m[0] * x + m[1] * y + m[2], m[3] * x + m[4] * y + m[5]};
    }

    /** Возвращает мировые координаты [x, y] начала кости. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public double[] координаты_начала(String имя) {
        кость(имя);
        ensureUpdated();
        double[] m = мировыеМатрицы.get(имя);
        return new double[] {m[2], m[5]};
    }

    /** Возвращает мировые координаты [x, y] конца кости (локальная точка (длина, 0)). */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public double[] координаты_конца(String имя) {
        КостьСкелета b = кость(имя);
        ensureUpdated();
        return transformPoint(мировыеМатрицы.get(имя), b.длина(), 0.0);
    }

    /** Мировой угол направления локальной оси +X кости в градусах. */
    public double мировой_угол(String имя) {
        кость(имя);
        ensureUpdated();
        double[] m = мировыеМатрицы.get(имя);
        return Math.toDegrees(Math.atan2(m[3], m[0]));
    }

    /**
     * Аналитическая двухкостная обратная кинематика (IK): поворачивает верхнюю и нижнюю кости,
     * чтобы конец нижней кости максимально точно попал в мировую точку (цельX, цельY).
     */
    public void навести_двухкостную_цепочку(
            String верхняя, String нижняя, double цельX, double цельY, boolean сгибПоЧасовой) {
        if (!Double.isFinite(цельX) || !Double.isFinite(цельY)) {
            throw new IllegalArgumentException("Целевые координаты IK должны быть конечными");
        }
        КостьСкелета upper = кость(верхняя);
        КостьСкелета lower = кость(нижняя);
        if (!upper.имя().equals(lower.родитель())) {
            throw new IllegalArgumentException("Нижняя кость должна быть прямым потомком верхней кости");
        }
        ensureUpdated();
        ПозаКости p1 = позы.get(upper.имя());
        ПозаКости p2 = позы.get(lower.имя());

        double[] parentM = upper.есть_родитель()
                ? мировыеМатрицы.get(upper.родитель())
                : new double[] {1, 0, кореньX, 0, 1, кореньY};
        double[] targetLocalParent = inverseTransformPoint(parentM, цельX, цельY);

        double shoulderX = upper.базовая_горизонталь() + p1.горизонтальное_смещение();
        double shoulderY = upper.базовая_вертикаль() + p1.вертикальное_смещение();
        double vx = targetLocalParent[0] - shoulderX;
        double vy = targetLocalParent[1] - shoulderY;

        double uScaleX = upper.горизонтальный_масштаб() * p1.горизонтальный_масштаб();
        double uScaleY = upper.вертикальный_масштаб() * p1.вертикальный_масштаб();
        double childOffX = (lower.базовая_горизонталь() + p2.горизонтальное_смещение()) * uScaleX;
        double childOffY = (lower.базовая_вертикаль() + p2.вертикальное_смещение()) * uScaleY;
        double l1 = Math.hypot(childOffX, childOffY);
        double l2 = lower.длина() * Math.abs(lower.горизонтальный_масштаб() * p2.горизонтальный_масштаб()) * Math.hypot(uScaleX, 0.0);
        // More accurately for non-rotated scale: child link along upper local X uses uScaleX/uScaleY cleanly for standard uniform scale; if non-zero childOff use its magnitude:
        if (Math.abs(uScaleX) > 1e-9 && Math.abs(uScaleY) > 1e-9) {
            l2 = lower.длина() * Math.abs(lower.горизонтальный_масштаб() * p2.горизонтальный_масштаб()) * (0.5 * (Math.abs(uScaleX) + Math.abs(uScaleY)));
        }
        if (l1 <= 1e-9 || l2 <= 1e-9) {
            throw new IllegalArgumentException("Длины костей для IK должны быть положительными");
        }

        double dist = Math.hypot(vx, vy);
        double minReach = Math.abs(l1 - l2) + 1e-6;
        double maxReach = l1 + l2 - 1e-6;
        double clamped = Math.max(minReach, Math.min(maxReach, dist));
        double targetAngle = dist < 1e-9 ? 0.0 : Math.atan2(vy, vx);

        double cosAlpha = clamp((l1 * l1 + clamped * clamped - l2 * l2) / (2.0 * l1 * clamped), -1.0, 1.0);
        double alpha = Math.acos(cosAlpha);
        double cosBeta = clamp((l1 * l1 + l2 * l2 - clamped * clamped) / (2.0 * l1 * l2), -1.0, 1.0);
        double bend = Math.PI - Math.acos(cosBeta);

        double sign = сгибПоЧасовой ? 1.0 : -1.0;
        double theta1WorldLocal = targetAngle - sign * alpha;
        double childOffsetAngle = Math.atan2(childOffY, childOffX);
        double upperTotalDeg = Math.toDegrees(theta1WorldLocal - childOffsetAngle);
        double lowerTotalDeg = Math.toDegrees(childOffsetAngle + sign * bend);

        установить_позу(upper.имя(), ПозаКости.создать(
                p1.горизонтальное_смещение(), p1.вертикальное_смещение(), upperTotalDeg - upper.базовый_угол(), p1.горизонтальный_масштаб(), p1.вертикальный_масштаб()));
        установить_позу(lower.имя(), ПозаКости.создать(
                p2.горизонтальное_смещение(), p2.вертикальное_смещение(), lowerTotalDeg - lower.базовый_угол(), p2.горизонтальный_масштаб(), p2.вертикальный_масштаб()));
    }

    private static double[] inverseTransformPoint(double[] m, double wx, double wy) {
        double det = m[0] * m[4] - m[1] * m[3];
        if (Math.abs(det) < 1e-12) throw new IllegalStateException("Вырожденная матрица родительской кости");
        double dx = wx - m[2], dy = wy - m[5];
        return new double[] {(m[4] * dx - m[1] * dy) / det, (-m[3] * dx + m[0] * dy) / det};
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /** Отладочная отрисовка костей и суставов скелета на холст. */
    public void рисовать(Холст холст) {
        рисовать(холст, Цвета.ТЁМНО_СИНИЙ, Цвета.ОРАНЖЕВЫЙ);
    }

    public void рисовать(Холст холст, Цвет цветКости, Цвет цветСустава) {
        Objects.requireNonNull(холст, "холст");
        Objects.requireNonNull(цветКости, "цветКости");
        Objects.requireNonNull(цветСустава, "цветСустава");
        ensureUpdated();
        Кисть jointBrush = Кисть.сплошная(цветСустава);
        for (КостьСкелета b : порядокОбхода) {
            double[] s = координаты_начала(b.имя());
            double[] e = координаты_конца(b.имя());
            if (b.длина() > 0.0) {
                холст.линия(s[0], s[1], e[0], e[1], цветКости, 2.0);
            }
            холст.заливка(Фигуры.окружность(s[0], s[1], 3.0), jointBrush);
        }
    }
}
