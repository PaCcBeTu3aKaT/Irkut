package иркут.игры.двумерные;

import иркут.графика.Холст;
import иркут.игры.Компонент;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Компонент сущности, отображающий двумерный {@link Спрайт}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.двумерные")
public final class КомпонентСпрайта extends Компонент {
    private Спрайт sprite;

    public КомпонентСпрайта(Спрайт спрайт) {
        this.sprite = Objects.requireNonNull(спрайт, "спрайт");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Спрайт спрайт() { return sprite; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void спрайт(Спрайт спрайт) {
        this.sprite = Objects.requireNonNull(спрайт, "спрайт");
    }

    @Override
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void при_отрисовке(Холст холст) {
        sprite.рисовать(холст);
    }
}
