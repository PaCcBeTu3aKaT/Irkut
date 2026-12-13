package иркут.игры.двумерные;

import иркут.графика.Холст;
import иркут.игры.Камера;
import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Набор упорядоченных параллакс-слоёв заднего плана.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.двумерные")
public final class ПараллаксФон {
    private final List<ПараллаксСлой> layers = new ArrayList<>();

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ПараллаксФон добавить(ПараллаксСлой слой) {
        layers.add(Objects.requireNonNull(слой, "слой"));
        return this;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<ПараллаксСлой> слои() {
        return List.copyOf(layers);
    }

    public int количество() { return layers.size(); }

    public void очистить() { layers.clear(); }

    public void обновить(double дельта) {
        for (ПараллаксСлой layer : layers) {
            layer.обновить(дельта);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void рисовать(Холст холст, Камера камера) {
        Objects.requireNonNull(холст, "холст");
        Objects.requireNonNull(камера, "камера");
        double cx = камера.координата_х();
        double cy = камера.координата_у();
        double w = камера.ширина();
        double h = камера.высота();
        for (ПараллаксСлой layer : layers) {
            layer.рисовать(холст, cx, cy, w, h);
        }
    }
}
