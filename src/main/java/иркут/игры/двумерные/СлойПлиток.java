package иркут.игры.двумерные;

import иркут.рантайм.IrkutMetadata;
import java.util.Arrays;
import java.util.Objects;

/**
 * Двумерная сетка идентификаторов плиток для одного слоя плиточной карты (0 означает пустую ячейку).
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.двумерные")
public final class СлойПлиток {
    private final String name;
    private final int width;
    private final int height;
    private final int[] cells;
    private boolean visible = true;
    private boolean solid;
    private double opacity = 1.0;

    public СлойПлиток(String имя, int ширина, int высота) {
        this.name = Objects.requireNonNull(имя, "имя");
        if (имя.isBlank()) {
            throw new IllegalArgumentException("Пустое имя слоя");
        }
        if (ширина <= 0 || высота <= 0) {
            throw new IllegalArgumentException("Размеры слоя должны быть положительными: " + ширина + "x" + высота);
        }
        this.width = ширина;
        this.height = высота;
        this.cells = new int[Math.multiplyExact(ширина, высота)];
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String имя() { return name; }

    public int ширина() { return width; }
    public int высота() { return height; }

    public boolean видим() { return visible; }
    public void видим(boolean значение) { this.visible = значение; }

    public boolean твёрдый() { return solid; }
    public void твёрдый(boolean значение) { this.solid = значение; }

    public double прозрачность() { return opacity; }

    public void прозрачность(double значение) {
        if (!Double.isFinite(значение) || значение < 0.0 || значение > 1.0) {
            throw new IllegalArgumentException("Прозрачность слоя должна быть в [0, 1]: " + значение);
        }
        this.opacity = значение;
    }

    public boolean в_границах(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height;
    }

    private int index(int x, int y) {
        if (!в_границах(x, y)) {
            throw new IndexOutOfBoundsException("Ячейка вне слоя: (" + x + ", " + y + ")");
        }
        return y * width + x;
    }

    public int плитка(int x, int y) {
        return cells[index(x, y)];
    }

    public void установить(int x, int y, int id) {
        if (id < 0) {
            throw new IllegalArgumentException("Идентификатор плитки не может быть отрицательным: " + id);
        }
        cells[index(x, y)] = id;
    }

    public void заполнить(int id) {
        if (id < 0) {
            throw new IllegalArgumentException("Идентификатор плитки не может быть отрицательным: " + id);
        }
        Arrays.fill(cells, id);
    }

    public void заполнить_область(int x, int y, int ширина, int высота, int id) {
        if (id < 0) {
            throw new IllegalArgumentException("Идентификатор плитки не может быть отрицательным: " + id);
        }
        int x0 = Math.max(0, x);
        int y0 = Math.max(0, y);
        int x1 = Math.min(this.width, x + ширина);
        int y1 = Math.min(this.height, y + высота);
        for (int cy = y0; cy < y1; cy++) {
            for (int cx = x0; cx < x1; cx++) {
                cells[cy * this.width + cx] = id;
            }
        }
    }

    public void очистить() {
        Arrays.fill(cells, 0);
    }
}
