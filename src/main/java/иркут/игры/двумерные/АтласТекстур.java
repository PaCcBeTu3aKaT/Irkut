package иркут.игры.двумерные;

import иркут.изображения.Изображение;
import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Атлас текстур: именованные области и равномерная нарезка спрайт-листа по сетке.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.двумерные")
public final class АтласТекстур {
    private final Изображение source;
    private final Map<String, ОбластьТекстуры> named = new LinkedHashMap<>();
    private final List<ОбластьТекстуры> indexed = new ArrayList<>();

    public АтласТекстур(Изображение источник) {
        this.source = Objects.requireNonNull(источник, "источник");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static АтласТекстур из_сетки(
            Изображение лист,
            int ширина_ячейки,
            int высота_ячейки,
            int отступ,
            int интервал) {
        Objects.requireNonNull(лист, "лист");
        if (ширина_ячейки <= 0 || высота_ячейки <= 0 || отступ < 0 || интервал < 0) {
            throw new IllegalArgumentException("Некорректные параметры сетки атласа");
        }
        АтласТекстур atlas = new АтласТекстур(лист);
        int stepX = ширина_ячейки + интервал;
        int stepY = высота_ячейки + интервал;
        int index = 0;
        for (int y = отступ; y + высота_ячейки <= лист.высота(); y += stepY) {
            for (int x = отступ; x + ширина_ячейки <= лист.ширина(); x += stepX) {
                ОбластьТекстуры region = new ОбластьТекстуры(лист, x, y, ширина_ячейки, высота_ячейки);
                atlas.indexed.add(region);
                atlas.named.put("кадр_" + index, region);
                index++;
            }
        }
        return atlas;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static АтласТекстур из_сетки(Изображение лист, int ширина_ячейки, int высота_ячейки) {
        return из_сетки(лист, ширина_ячейки, высота_ячейки, 0, 0);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Изображение источник() { return source; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ОбластьТекстуры добавить(String имя, int x, int y, int ширина, int высота) {
        Objects.requireNonNull(имя, "имя");
        if (имя.isBlank()) {
            throw new IllegalArgumentException("Пустое имя области");
        }
        ОбластьТекстуры region = new ОбластьТекстуры(source, x, y, ширина, высота);
        named.put(имя, region);
        indexed.add(region);
        return region;
    }

    public boolean есть(String имя) {
        Objects.requireNonNull(имя, "имя");
        return named.containsKey(имя);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ОбластьТекстуры область(String имя) {
        Objects.requireNonNull(имя, "имя");
        ОбластьТекстуры region = named.get(имя);
        if (region == null) {
            throw new NoSuchElementException("Область не найдена в атласе: " + имя);
        }
        return region;
    }

    public int кадров() { return indexed.size(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ОбластьТекстуры кадр(int индекс) {
        return indexed.get(Objects.checkIndex(индекс, indexed.size()));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<ОбластьТекстуры> кадры() {
        return List.copyOf(indexed);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<String> имена() {
        return List.copyOf(named.keySet());
    }
}
