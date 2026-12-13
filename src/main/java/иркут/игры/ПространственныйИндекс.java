package иркут.игры;

import иркут.рантайм.IrkutMetadata;
import java.util.*;

/** Пространственная хеш-сетка с явным обновлением мировых AABB. Большие области обрабатываются без разрастания сетки. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public final class ПространственныйИндекс {
    private record Cell(long x, long y) {}
    private static final int MAX_CELLS = 4096;
    private final double size;
    private final Map<Сущность, Прямоугольник> bounds = new LinkedHashMap<>();
    private final Map<Cell, Set<Сущность>> grid = new HashMap<>();
    private final Set<Сущность> large = new LinkedHashSet<>();
    public ПространственныйИндекс(double размер_ячейки) { size = Прямоугольник.положительное(размер_ячейки, "размер_ячейки"); }
    private long cell(double v) { double x = Math.floor(v / size); if (!Double.isFinite(x) || Math.abs(x) > 1_000_000_000_000L) throw new IllegalArgumentException("Координата вне диапазона сетки"); return (long)x; }
    private List<Cell> cells(Прямоугольник r) {
        long x = cell(r.лево()), y = cell(r.верх()), x1 = cell(r.право()), y1 = cell(r.низ());
        long w = x1-x+1, h = y1-y+1;
        if (w > MAX_CELLS || h > MAX_CELLS || w*h > MAX_CELLS) return null;
        var result = new ArrayList<Cell>((int)(w*h));
        for (long j=y;j<=y1;j++) for (long i=x;i<=x1;i++) result.add(new Cell(i,j));
        return result;
    }
    public void обновить(Сущность сущность, Прямоугольник область) {
        Objects.requireNonNull(сущность); if (!сущность.жива()) throw new IllegalArgumentException("Уничтоженная сущность");
        var keys = cells(Objects.requireNonNull(область)); удалить(сущность); bounds.put(сущность, область);
        if (keys == null) large.add(сущность); else for (var k : keys) grid.computeIfAbsent(k, c -> new LinkedHashSet<>()).add(сущность);
    }
    public boolean удалить(Сущность сущность) {
        var old = bounds.remove(сущность); if (old == null) return false;
        var keys = cells(old);
        if (keys == null) large.remove(сущность); else for (var k : keys) { var bucket = grid.get(k); bucket.remove(сущность); if (bucket.isEmpty()) grid.remove(k); }
        return true;
    }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<Сущность> найти(Прямоугольник область) {
        var keys = cells(Objects.requireNonNull(область));
        Set<Сущность> candidates = new HashSet<>();
        if (keys == null) candidates.addAll(bounds.keySet()); else { candidates.addAll(large); for (var k : keys) { var bucket = grid.get(k); if (bucket != null) candidates.addAll(bucket); } }
        return candidates.stream().filter(e -> e.жива() && область.пересекает(bounds.get(e))).sorted(Comparator.comparingLong(Сущность::идентификатор)).toList();
    }
    public int количество() { return bounds.size(); }
    public void очистить() { bounds.clear(); grid.clear(); large.clear(); }
    public void удалить_уничтоженные() { for (var e : List.copyOf(bounds.keySet())) if (!e.жива()) удалить(e); }
}
