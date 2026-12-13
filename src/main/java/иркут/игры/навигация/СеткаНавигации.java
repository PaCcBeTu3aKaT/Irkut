package иркут.игры.навигация;

import иркут.игры.двумерные.ПлиточнаяКарта;
import иркут.игры.двумерные.СлойПлиток;
import иркут.рантайм.IrkutMetadata;
import java.util.Arrays;
import java.util.Objects;

/**
 * Двумерная навигационная сетка проходимости и стоимости ячеек.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.навигация")
public final class СеткаНавигации {
    private final int width;
    private final int height;
    private final double[] costs;
    private final boolean[] blocked;
    private boolean allowDiagonals = true;
    private boolean allowCornerCutting = false;

    public СеткаНавигации(int ширина, int высота) {
        if (ширина <= 0 || высота <= 0) {
            throw new IllegalArgumentException("Размеры сетки должны быть положительными: " + ширина + "x" + высота);
        }
        this.width = ширина;
        this.height = высота;
        int total = Math.multiplyExact(ширина, высота);
        this.costs = new double[total];
        this.blocked = new boolean[total];
        Arrays.fill(this.costs, 1.0);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static СеткаНавигации из_карты(ПлиточнаяКарта карта) {
        Objects.requireNonNull(карта, "карта");
        СеткаНавигации grid = new СеткаНавигации(карта.ширина_в_плитках(), карта.высота_в_плитках());
        for (int y = 0; y < grid.height; y++) {
            for (int x = 0; x < grid.width; x++) {
                if (карта.твёрдая_ячейка(x, y)) {
                    grid.заблокировать(x, y);
                }
            }
        }
        return grid;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static СеткаНавигации из_слоя(СлойПлиток слой) {
        Objects.requireNonNull(слой, "слой");
        СеткаНавигации grid = new СеткаНавигации(слой.ширина(), слой.высота());
        for (int y = 0; y < grid.height; y++) {
            for (int x = 0; x < grid.width; x++) {
                if (слой.плитка(x, y) > 0) {
                    grid.заблокировать(x, y);
                }
            }
        }
        return grid;
    }

    public int ширина() { return width; }
    public int высота() { return height; }

    public boolean диагонали() { return allowDiagonals; }
    public void диагонали(boolean разрешить) { this.allowDiagonals = разрешить; }

    public boolean срез_углов() { return allowCornerCutting; }
    public void срез_углов(boolean разрешить) { this.allowCornerCutting = разрешить; }

    public boolean в_границах(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height;
    }

    private int index(int x, int y) {
        if (!в_границах(x, y)) {
            throw new IndexOutOfBoundsException("Ячейка вне сетки: (" + x + ", " + y + ")");
        }
        return y * width + x;
    }

    public boolean проходима(int x, int y) {
        return в_границах(x, y) && !blocked[y * width + x];
    }

    public double стоимость(int x, int y) {
        return costs[index(x, y)];
    }

    public void стоимость(int x, int y, double вес) {
        if (!Double.isFinite(вес) || вес < 1.0) {
            throw new IllegalArgumentException("Стоимость ячейки должна быть >= 1.0: " + вес);
        }
        costs[index(x, y)] = вес;
    }

    public void заблокировать(int x, int y) {
        blocked[index(x, y)] = true;
    }

    public void разблокировать(int x, int y) {
        blocked[index(x, y)] = false;
    }

    public void очистить_препятствия() {
        Arrays.fill(blocked, false);
        Arrays.fill(costs, 1.0);
    }
}
