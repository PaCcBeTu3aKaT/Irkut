package иркут.игры.сцены;

import иркут.графика.Холст;
import иркут.игры.ВремяКадра;
import иркут.игры.ИгровойКонтекст;
import иркут.игры.Камера;
import иркут.игры.Мир;
import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Базовый класс игровой сцены со встроенным игровым миром и жизненным циклом.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры.сцены")
public abstract class Сцена {
    private final Мир world = new Мир();
    private СостояниеСцены state = СостояниеСцены.СОЗДАНА;
    private МенеджерСцен manager;
    private boolean transparent;
    private boolean blocksUpdate = true;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public final Мир мир() { return world; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public final Камера камера() { return world.камера(); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public final СостояниеСцены состояние() { return state; }

    public final МенеджерСцен менеджер() { return manager; }

    public final boolean прозрачная() { return transparent; }
    public final void прозрачная(boolean значение) { this.transparent = значение; }

    public final boolean блокирует_обновление() { return blocksUpdate; }
    public final void блокирует_обновление(boolean значение) { this.blocksUpdate = значение; }

    final void bindManager(МенеджерСцен manager) {
        this.manager = manager;
    }

    final void setState(СостояниеСцены next) {
        this.state = Objects.requireNonNull(next);
    }

    public void при_создании(ИгровойКонтекст контекст) {}
    public void при_входе(ИгровойКонтекст контекст) {}

    public void при_обновлении(ИгровойКонтекст контекст, ВремяКадра время) {
        world.обновить(время);
    }

    public void при_фиксированном_обновлении(ИгровойКонтекст контекст, double шаг) {
        world.фиксированное_обновление(шаг);
    }

    public void при_отрисовке(ИгровойКонтекст контекст, Холст холст) {
        world.отрисовать(холст);
    }

    public void при_изменении_размера(ИгровойКонтекст контекст, int ширина, int высота) {
        world.камера().размер(контекст.ширина(), контекст.высота());
    }

    public void при_паузе(ИгровойКонтекст контекст) {}
    public void при_возобновлении(ИгровойКонтекст контекст) {}
    public void при_выходе(ИгровойКонтекст контекст) {}

    public void при_закрытии(ИгровойКонтекст контекст) {
        world.очистить();
    }
}
