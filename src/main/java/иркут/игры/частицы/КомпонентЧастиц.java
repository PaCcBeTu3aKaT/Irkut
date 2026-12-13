package иркут.игры.частицы;

import иркут.графика.Холст;
import иркут.игры.ВремяКадра;
import иркут.игры.Компонент;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Компонент сущности, управляющий {@link СистемаЧастиц}.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.частицы")
public final class КомпонентЧастиц extends Компонент {
    private final СистемаЧастиц system;

    public КомпонентЧастиц(ПараметрыЧастиц параметры) {
        this(new СистемаЧастиц(параметры));
    }

    public КомпонентЧастиц(СистемаЧастиц система) {
        this.system = Objects.requireNonNull(система, "система");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public СистемаЧастиц система() { return system; }

    @Override
    public void при_обновлении(ВремяКадра время) {
        system.обновить(время.дельта());
    }

    @Override
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void при_отрисовке(Холст холст) {
        system.рисовать(холст);
    }
}
