package иркут.игры;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/** Неизменяемый снимок количества сущностей, компонентов и временных показателей. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public final class ОтладкаИгры {
    private final int entities, active, components, systems;
    private final ВремяКадра time;
    public ОтладкаИгры(Мир мир, ВремяКадра время) {
        Objects.requireNonNull(мир); time = Objects.requireNonNull(время);
        int e=0,a=0,c=0;
        for (var entity : мир.выбрать(new ЗапросСущностей().только_активные(false))) { e++; if (entity.активна_в_иерархии()) a++; c += entity.компоненты().size(); }
        entities=e; active=a; components=c; systems=мир.системы().количество();
    }
    public int сущностей() { return entities; }
    public int активных_сущностей() { return active; }
    public int компонентов() { return components; }
    public int систем() { return systems; }
    public double кадров_в_секунду() { return time.кадров_в_секунду(); }
    public double время_кадра_мс() { return time.немасштабированная_дельта()*1000; }
    public int фиксированных_шагов() { return time.шагов_в_кадре(); }
}
