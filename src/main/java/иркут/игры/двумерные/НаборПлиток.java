package иркут.игры.двумерные;

import иркут.рантайм.IrkutMetadata;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Набор плиток (tileset): соответствие идентификаторов (1..N) областям текстур и свойствам проходимости.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.двумерные")
public final class НаборПлиток {
    private final АтласТекстур atlas;
    private final int tileWidth;
    private final int tileHeight;
    private final Map<Integer, Boolean> solidOverrides = new HashMap<>();
    private final Map<Integer, String> tags = new HashMap<>();

    public НаборПлиток(АтласТекстур атлас, int ширина_плитки, int высота_плитки) {
        this.atlas = Objects.requireNonNull(атлас, "атлас");
        if (ширина_плитки <= 0 || высота_плитки <= 0) {
            throw new IllegalArgumentException("Размеры плитки должны быть положительными");
        }
        this.tileWidth = ширина_плитки;
        this.tileHeight = высота_плитки;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public АтласТекстур атлас() { return atlas; }

    public int ширина_плитки() { return tileWidth; }
    public int высота_плитки() { return tileHeight; }
    public int количество() { return atlas.кадров(); }

    public boolean есть(int id) {
        return id >= 1 && id <= atlas.кадров();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ОбластьТекстуры область(int id) {
        if (!есть(id)) {
            throw new IllegalArgumentException("Неизвестный идентификатор плитки: " + id);
        }
        return atlas.кадр(id - 1);
    }

    public void твёрдая(int id, boolean значение) {
        if (id < 1) {
            throw new IllegalArgumentException("Идентификатор плитки должен быть >= 1: " + id);
        }
        solidOverrides.put(id, значение);
    }

    public boolean твёрдая(int id) {
        return solidOverrides.getOrDefault(id, false);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void метка(int id, String метка) {
        if (id < 1) {
            throw new IllegalArgumentException("Идентификатор плитки должен быть >= 1: " + id);
        }
        tags.put(id, Objects.requireNonNull(метка, "метка"));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String метка(int id) {
        return tags.getOrDefault(id, "");
    }
}
