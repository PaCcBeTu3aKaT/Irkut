package иркут.игры.двумерные;

import иркут.графика.Холст;
import иркут.игры.Компонент;
import иркут.игры.Мир;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Компонент сущности, отображающий {@link ПлиточнаяКарта} с отсечением по камере мира.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.двумерные")
public final class КомпонентПлиточнойКарты extends Компонент {
    private ПлиточнаяКарта map;
    private boolean cullByCamera = true;

    public КомпонентПлиточнойКарты(ПлиточнаяКарта карта) {
        this.map = Objects.requireNonNull(карта, "карта");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПлиточнаяКарта карта() { return map; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void карта(ПлиточнаяКарта карта) {
        this.map = Objects.requireNonNull(карта, "карта");
    }

    public boolean отсекать_камерой() { return cullByCamera; }
    public void отсекать_камерой(boolean значение) { this.cullByCamera = значение; }

    @Override
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void при_отрисовке(Холст холст) {
        Мир world = сущность().мир();
        if (cullByCamera && world != null && world.применять_камеру()) {
            map.рисовать(холст, world.камера());
        } else {
            map.рисовать(холст);
        }
    }
}
