package иркут.игры.навигация;

import иркут.рантайм.IrkutMetadata;
import java.util.List;
import java.util.Objects;

/**
 * Результат поиска маршрута на {@link СеткаНавигации}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.навигация")
public final class РезультатПути {
    private static final РезультатПути EMPTY = new РезультатПути(false, List.of(), Double.POSITIVE_INFINITY);

    private final boolean found;
    private final List<ТочкаСетки> points;
    private final double totalCost;

    РезультатПути(boolean found, List<ТочкаСетки> points, double totalCost) {
        this.found = found;
        this.points = List.copyOf(Objects.requireNonNull(points, "точки"));
        this.totalCost = totalCost;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static РезультатПути не_найден() {
        return EMPTY;
    }

    public boolean найден() { return found; }
    public boolean пустой() { return points.isEmpty(); }
    public int длина() { return points.size(); }
    public double стоимость() { return totalCost; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<ТочкаСетки> точки() { return points; }
}
