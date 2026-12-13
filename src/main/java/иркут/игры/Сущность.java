package иркут.игры;

import иркут.графика.Холст;
import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Игровая сущность с преобразованием, иерархией потомков и набором компонентов.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public final class Сущность {
    private final long id;
    private String name;
    private String tag = "";
    private int layer;
    private boolean active = true;
    private boolean alive = true;
    private final Преобразование transform;

    private Мир world;
    private long orderInWorld;
    private Сущность parent;
    private final List<Сущность> children = new ArrayList<>();
    private final Map<Class<? extends Компонент>, Компонент> components = new LinkedHashMap<>();

    public Сущность() {
        this("Сущность");
    }

    public Сущность(String имя) {
        this.id = Мир.следующийИд();
        this.name = Objects.requireNonNull(имя, "имя");
        this.transform = new Преобразование(this);
    }

    public long идентификатор() { return id; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String имя() { return name; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void имя(String имя) { this.name = Objects.requireNonNull(имя, "имя"); }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String тег() { return tag; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void тег(String тег) { this.tag = Objects.requireNonNull(тег, "тег"); }

    public int слой() { return layer; }
    public void слой(int слой) { this.layer = слой; }

    public boolean активна() { return active; }
    public void активна(boolean значение) { this.active = значение; }

    public boolean активна_в_иерархии() {
        for (Сущность e = this; e != null; e = e.parent) {
            if (!e.alive || !e.active) {
                return false;
            }
        }
        return true;
    }

    public boolean жива() { return alive; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Преобразование преобразование() { return transform; }

    public Мир мир() { return world; }
    public boolean в_мире() { return world != null; }
    public Сущность родитель() { return parent; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<Сущность> потомки() {
        return List.copyOf(children);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void добавить_потомка(Сущность потомок) {
        Objects.requireNonNull(потомок, "потомок");
        if (!alive || !потомок.alive) {
            throw new IllegalStateException("Нельзя связывать уничтоженные сущности");
        }
        if (потомок == this || isDescendantOf(потомок)) {
            throw new IllegalArgumentException("Циклическая иерархия сущностей недопустима");
        }
        if (потомок.parent == this) {
            return;
        }
        if (потомок.world != null && this.world != null && потомок.world != this.world) {
            throw new IllegalArgumentException("Потомок принадлежит другому миру");
        }
        if (потомок.parent != null) {
            потомок.parent.children.remove(потомок);
        }
        потомок.parent = this;
        children.add(потомок);
        if (this.world != null && потомок.world == null) {
            this.world.attachSubtree(потомок);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean удалить_потомка(Сущность потомок) {
        Objects.requireNonNull(потомок, "потомок");
        if (потомок.parent != this) {
            return false;
        }
        потомок.parent = null;
        return children.remove(потомок);
    }

    private boolean isDescendantOf(Сущность candidate) {
        for (Сущность p = this.parent; p != null; p = p.parent) {
            if (p == candidate) {
                return true;
            }
        }
        return false;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public <T extends Компонент> T добавить_компонент(T компонент) {
        Objects.requireNonNull(компонент, "компонент");
        if (!alive) {
            throw new IllegalStateException("Нельзя добавить компонент уничтоженной сущности");
        }
        Class<? extends Компонент> type = компонент.getClass();
        if (components.containsKey(type)) {
            throw new IllegalArgumentException("Компонент типа " + type.getSimpleName() + " уже добавлен");
        }
        компонент.attach(this);
        components.put(type, компонент);
        if (world != null) world.invalidateIndex();
        try { компонент.при_добавлении(); }
        catch (RuntimeException | Error e) {
            if (components.remove(type, компонент)) {
                try { компонент.при_удалении(); } catch (RuntimeException | Error cleanup) { if (e != cleanup) e.addSuppressed(cleanup); }
                finally { компонент.detach(); }
            }
            if (world != null) world.invalidateIndex();
            throw e;
        }
        return компонент;
    }

    public <T extends Компонент> T найти_компонент(Class<T> тип) {
        Objects.requireNonNull(тип, "тип");
        Компонент exact = components.get(тип);
        if (exact != null) {
            return тип.cast(exact);
        }
        for (Компонент c : components.values()) {
            if (тип.isInstance(c)) {
                return тип.cast(c);
            }
        }
        return null;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public <T extends Компонент> T компонент(Class<T> тип) {
        T found = найти_компонент(тип);
        if (found == null) {
            throw new NoSuchElementException("Компонент не найден: " + тип.getSimpleName());
        }
        return found;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean есть_компонент(Class<? extends Компонент> тип) {
        return найти_компонент(тип) != null;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean удалить_компонент(Class<? extends Компонент> тип) {
        Компонент found = найти_компонент(тип);
        if (found == null) {
            return false;
        }
        components.remove(found.getClass());
        if (world != null) world.invalidateIndex();
        try { found.при_удалении(); } finally { found.detach(); }
        return true;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<Компонент> компоненты() {
        return List.copyOf(components.values());
    }

    public void уничтожить() {
        if (!alive) {
            return;
        }
        alive = false;
        if (world != null) world.invalidateIndex();
        for (Сущность child : List.copyOf(children)) {
            child.уничтожить();
        }
        if (world != null) {
            world.удалить(this);
        } else {
            disposeNow();
        }
    }

    void setWorld(Мир world, long order) {
        this.world = world;
        this.orderInWorld = order;
    }

    long orderInWorld() {
        return orderInWorld;
    }

    void disposeNow() {
        alive = false;
        if (parent != null) {
            parent.children.remove(this);
            parent = null;
        }
        children.clear();
        for (Компонент c : List.copyOf(components.values())) {
            c.при_удалении();
            c.detach();
        }
        components.clear();
        world = null;
    }

    void runUpdate(ВремяКадра time) {
        if (!активна_в_иерархии()) {
            return;
        }
        for (Компонент c : List.copyOf(components.values())) {
            if (!alive) {
                break;
            }
            if (c.прикреплён() && c.сущность() == this && c.активен()) {
                c.ensureStarted();
                if (!c.прикреплён() || c.сущность() != this || !c.активен() || !alive) continue;
                c.при_обновлении(time);
            }
        }
    }

    void runFixedUpdate(double step) {
        if (!активна_в_иерархии()) {
            return;
        }
        for (Компонент c : List.copyOf(components.values())) {
            if (!alive) {
                break;
            }
            if (c.прикреплён() && c.сущность() == this && c.активен()) {
                c.ensureStarted();
                if (!c.прикреплён() || c.сущность() != this || !c.активен() || !alive) continue;
                c.при_фиксированном_обновлении(step);
            }
        }
    }

    void runRender(Холст canvas) {
        if (!активна_в_иерархии()) {
            return;
        }
        for (Компонент c : List.copyOf(components.values())) {
            if (!alive) {
                break;
            }
            if (c.прикреплён() && c.сущность() == this && c.активен()) {
                c.ensureStarted();
                if (!c.прикреплён() || c.сущность() != this || !c.активен() || !alive) continue;
                c.при_отрисовке(canvas);
            }
        }
    }
}
