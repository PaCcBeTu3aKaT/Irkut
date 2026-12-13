package иркут.игры;

import иркут.графика.Холст;
import иркут.рантайм.IrkutMetadata;

/**
 * Базовый класс модульного компонента игровой сущности.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public abstract class Компонент {
    private Сущность entity;
    private boolean enabled = true;
    private boolean started;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public final Сущность сущность() {
        if (entity == null) {
            throw new IllegalStateException("Компонент не прикреплён к сущности");
        }
        return entity;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public final Преобразование преобразование() {
        return сущность().преобразование();
    }

    public final boolean прикреплён() {
        return entity != null;
    }

    public final boolean активен() {
        return enabled;
    }

    public final void активен(boolean значение) {
        this.enabled = значение;
    }

    final void attach(Сущность owner) {
        if (this.entity != null) {
            throw new IllegalStateException("Компонент уже принадлежит другой сущности");
        }
        this.entity = owner;
        this.started = false;
    }

    final void detach() {
        this.entity = null;
        this.started = false;
    }

    final void ensureStarted() {
        if (!started && enabled && entity != null && entity.жива()) {
            started = true;
            при_запуске();
        }
    }

    public void при_добавлении() {}
    public void при_запуске() {}
    public void при_обновлении(ВремяКадра время) {}
    public void при_фиксированном_обновлении(double шаг) {}
    public void при_отрисовке(Холст холст) {}
    public void при_удалении() {}
}
