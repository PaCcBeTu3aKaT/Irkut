package иркут.игры.двумерные;

import иркут.графика.Холст;
import иркут.игры.Камера;
import иркут.игры.Прямоугольник;
import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Многослойная двумерная плиточная карта с проверкой столкновений и отсечением невидимых плиток.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.двумерные")
public final class ПлиточнаяКарта {
    private final НаборПлиток tileset;
    private final int widthInTiles;
    private final int heightInTiles;
    private final Map<String, СлойПлиток> layers = new LinkedHashMap<>();

    public ПлиточнаяКарта(НаборПлиток набор, int ширина_в_плитках, int высота_в_плитках) {
        this.tileset = Objects.requireNonNull(набор, "набор");
        if (ширина_в_плитках <= 0 || высота_в_плитках <= 0) {
            throw new IllegalArgumentException("Размеры карты должны быть положительными");
        }
        this.widthInTiles = ширина_в_плитках;
        this.heightInTiles = высота_в_плитках;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public НаборПлиток набор() { return tileset; }

    public int ширина_в_плитках() { return widthInTiles; }
    public int высота_в_плитках() { return heightInTiles; }
    public int ширина_плитки() { return tileset.ширина_плитки(); }
    public int высота_плитки() { return tileset.высота_плитки(); }
    public double мировая_ширина() { return (double) widthInTiles * tileset.ширина_плитки(); }
    public double мировая_высота() { return (double) heightInTiles * tileset.высота_плитки(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public СлойПлиток добавить_слой(String имя) {
        Objects.requireNonNull(имя, "имя");
        if (layers.containsKey(имя)) {
            throw new IllegalArgumentException("Слой уже существует: " + имя);
        }
        СлойПлиток layer = new СлойПлиток(имя, widthInTiles, heightInTiles);
        layers.put(имя, layer);
        return layer;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void добавить_слой(СлойПлиток слой) {
        Objects.requireNonNull(слой, "слой");
        if (слой.ширина() != widthInTiles || слой.высота() != heightInTiles) {
            throw new IllegalArgumentException("Размеры слоя не совпадают с размерами карты");
        }
        if (layers.containsKey(слой.имя())) {
            throw new IllegalArgumentException("Слой уже существует: " + слой.имя());
        }
        layers.put(слой.имя(), слой);
    }

    public boolean есть_слой(String имя) {
        Objects.requireNonNull(имя, "имя");
        return layers.containsKey(имя);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public СлойПлиток слой(String имя) {
        Objects.requireNonNull(имя, "имя");
        СлойПлиток found = layers.get(имя);
        if (found == null) {
            throw new NoSuchElementException("Слой не найден: " + имя);
        }
        return found;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<СлойПлиток> слои() {
        return List.copyOf(new ArrayList<>(layers.values()));
    }

    public int мир_в_ячейку_х(double мир_x) {
        return (int) Math.floor(мир_x / tileset.ширина_плитки());
    }

    public int мир_в_ячейку_у(double мир_y) {
        return (int) Math.floor(мир_y / tileset.высота_плитки());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Прямоугольник ячейка_в_мир(int cx, int cy) {
        return new Прямоугольник(
                (double) cx * tileset.ширина_плитки(),
                (double) cy * tileset.высота_плитки(),
                tileset.ширина_плитки(),
                tileset.высота_плитки()
        );
    }

    public boolean твёрдая_ячейка(int cx, int cy) {
        if (cx < 0 || cy < 0 || cx >= widthInTiles || cy >= heightInTiles) {
            return false;
        }
        for (СлойПлиток layer : layers.values()) {
            int id = layer.плитка(cx, cy);
            if (id > 0 && (layer.твёрдый() || tileset.твёрдая(id))) {
                return true;
            }
        }
        return false;
    }

    public boolean твёрдая_точка(double мир_x, double мир_y) {
        return твёрдая_ячейка(мир_в_ячейку_х(мир_x), мир_в_ячейку_у(мир_y));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean пересекает_твёрдое(Прямоугольник область) {
        Objects.requireNonNull(область, "область");
        if (область.пустой()) {
            return false;
        }
        double eps = 1e-9;
        int x0 = Math.max(0, мир_в_ячейку_х(область.лево()));
        int y0 = Math.max(0, мир_в_ячейку_у(область.верх()));
        int x1 = Math.min(widthInTiles - 1, мир_в_ячейку_х(область.право() - eps));
        int y1 = Math.min(heightInTiles - 1, мир_в_ячейку_у(область.низ() - eps));
        for (int cy = y0; cy <= y1; cy++) {
            for (int cx = x0; cx <= x1; cx++) {
                if (твёрдая_ячейка(cx, cy)) {
                    return true;
                }
            }
        }
        return false;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void рисовать(Холст холст) {
        drawRange(холст, 0, 0, widthInTiles - 1, heightInTiles - 1);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void рисовать(Холст холст, Камера камера) {
        Objects.requireNonNull(камера, "камера");
        Прямоугольник vis = камера.видимая_область();
        int x0 = Math.max(0, мир_в_ячейку_х(vis.лево()));
        int y0 = Math.max(0, мир_в_ячейку_у(vis.верх()));
        int x1 = Math.min(widthInTiles - 1, мир_в_ячейку_х(vis.право()));
        int y1 = Math.min(heightInTiles - 1, мир_в_ячейку_у(vis.низ()));
        drawRange(холст, x0, y0, x1, y1);
    }

    private void drawRange(Холст холст, int x0, int y0, int x1, int y1) {
        Objects.requireNonNull(холст, "холст");
        if (x1 < x0 || y1 < y0) {
            return;
        }
        int tw = tileset.ширина_плитки();
        int th = tileset.высота_плитки();
        for (СлойПлиток layer : layers.values()) {
            if (!layer.видим() || layer.прозрачность() <= 0.0) {
                continue;
            }
            холст.сохранить();
            try {
                if (layer.прозрачность() < 1.0) {
                    холст.непрозрачность(layer.прозрачность());
                }
                for (int cy = y0; cy <= y1; cy++) {
                    double py = (double) cy * th;
                    for (int cx = x0; cx <= x1; cx++) {
                        int id = layer.плитка(cx, cy);
                        if (id > 0 && tileset.есть(id)) {
                            tileset.область(id).рисовать(холст, (double) cx * tw, py, tw, th);
                        }
                    }
                }
            } finally {
                холст.восстановить();
            }
        }
    }
}
