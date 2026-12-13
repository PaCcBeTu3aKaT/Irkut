package иркут.игры;

import иркут.графика.Холст;
import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import иркут.события.ШинаСобытий;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Игровой мир: управление сущностями, их иерархией, отложенным удалением, камерой и таймерами.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public final class Мир {
    private static final AtomicLong IDS = new AtomicLong(1);
    private static final Comparator<Сущность> RENDER_ORDER =
            Comparator.<Сущность>comparingInt(Сущность::слой).thenComparingLong(Сущность::orderInWorld);

    private final List<Сущность> entities = new ArrayList<>();
    private final Set<Сущность> pendingAdd = new LinkedHashSet<>();
    private final Set<Сущность> pendingRemove = new LinkedHashSet<>();
    private final ПланировщикЗадач timers = new ПланировщикЗадач();
    private Камера camera = new Камера(800, 600);
    private boolean useCamera = true;
    private long nextOrder;
    private int iterationDepth;
    private final Map<Class<? extends Компонент>, List<Сущность>> componentIndex = new HashMap<>();
    private final СистемаКомпонентов systems = new СистемаКомпонентов();
    private final ШинаСобытий events = new ШинаСобытий();

    void invalidateIndex() { componentIndex.clear(); }
    private boolean visible(Сущность e) { return e.жива() && !pendingRemove.contains(e); }
    private List<Сущность> indexed(Class<? extends Компонент> type) {
        return componentIndex.computeIfAbsent(type, t -> entities.stream().filter(e -> visible(e) && e.есть_компонент(t)).toList());
    }
    /** Запрос по обязательным и исключённым типам, тегу и активности. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public List<Сущность> выбрать(ЗапросСущностей запрос) {
        Objects.requireNonNull(запрос);
        List<Сущность> candidates = entities;
        for (var type : запрос.required) { var list = indexed(type); if (list.size() < candidates.size()) candidates = list; }
        return candidates.stream().filter(e -> visible(e) && запрос.matches(e)).toList();
    }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public СистемаКомпонентов системы() { return systems; }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ШинаСобытий события() { return events; }


    static long следующийИд() {
        return IDS.getAndIncrement();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Камера камера() {
        return camera;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void камера(Камера камера) {
        this.camera = Objects.requireNonNull(камера, "камера");
    }

    public boolean применять_камеру() { return useCamera; }
    public void применять_камеру(boolean значение) { this.useCamera = значение; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПланировщикЗадач таймеры() {
        return timers;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Сущность создать_сущность() {
        return создать_сущность("Сущность");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Сущность создать_сущность(String имя) {
        Сущность e = new Сущность(имя);
        добавить(e);
        return e;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void добавить(Сущность сущность) {
        Objects.requireNonNull(сущность, "сущность");
        if (!сущность.жива()) {
            throw new IllegalStateException("Нельзя добавить уничтоженную сущность");
        }
        if (сущность.мир() != null && сущность.мир() != this) {
            throw new IllegalArgumentException("Сущность уже принадлежит другому миру");
        }
        attachSubtree(сущность);
    }

    void attachSubtree(Сущность root) {
        if (root.мир() == null) {
            root.setWorld(this, nextOrder++);
            invalidateIndex();
            if (iterationDepth > 0) {
                pendingAdd.add(root);
            } else {
                entities.add(root);
            }
        }
        for (Сущность child : root.потомки()) {
            attachSubtree(child);
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void удалить(Сущность сущность) {
        Objects.requireNonNull(сущность, "сущность");
        if (сущность.мир() != this) {
            return;
        }
        invalidateIndex();
        if (iterationDepth > 0) {
            pendingRemove.add(сущность);
        } else {
            entities.remove(сущность);
            pendingAdd.remove(сущность);
            сущность.disposeNow();
        }
    }

    public void применить_изменения() {
        if (iterationDepth > 0) {
            return;
        }
        if (!pendingAdd.isEmpty() || !pendingRemove.isEmpty()) invalidateIndex();
        if (!pendingAdd.isEmpty()) {
            for (Сущность e : pendingAdd) {
                if (e.мир() == this && !pendingRemove.contains(e) && !entities.contains(e)) {
                    entities.add(e);
                }
            }
            pendingAdd.clear();
        }
        if (!pendingRemove.isEmpty()) {
            for (Сущность e : List.copyOf(pendingRemove)) {
                entities.remove(e);
                e.disposeNow();
            }
            pendingRemove.clear();
        }
    }

    public int количество() {
        return entities.size();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<Сущность> сущности() {
        return List.copyOf(entities);
    }

    public Сущность найти_по_имени(String имя) {
        Objects.requireNonNull(имя, "имя");
        for (Сущность e : entities) {
            if (e.жива() && e.имя().equals(имя)) {
                return e;
            }
        }
        return null;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public Сущность сущность(String имя) {
        Сущность found = найти_по_имени(имя);
        if (found == null) {
            throw new NoSuchElementException("Сущность не найдена: " + имя);
        }
        return found;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public List<Сущность> по_тегу(String тег) {
        Objects.requireNonNull(тег, "тег");
        List<Сущность> result = new ArrayList<>();
        for (Сущность e : entities) {
            if (e.жива() && e.тег().equals(тег)) {
                result.add(e);
            }
        }
        return List.copyOf(result);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public List<Сущность> с_компонентом(Class<? extends Компонент> тип) {
        Objects.requireNonNull(тип, "тип");
        List<Сущность> result = new ArrayList<>();
        for (Сущность e : entities) {
            if (e.жива() && e.есть_компонент(тип)) {
                result.add(e);
            }
        }
        return List.copyOf(result);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void обновить(ВремяКадра время) {
        Objects.requireNonNull(время, "время");
        iterationDepth++;
        try {
            timers.обновить(время.дельта());
            camera.обновить(время.немасштабированная_дельта());
            systems.run(this, время, 0);
            for (Сущность e : entities) {
                if (visible(e)) {
                    e.runUpdate(время);
                }
            }
        } finally {
            iterationDepth--;
            применить_изменения();
        }
    }

    public void фиксированное_обновление(double шаг) {
        double dt = Прямоугольник.положительное(шаг, "шаг");
        iterationDepth++;
        try {
            systems.run(this, null, dt);
            for (Сущность e : entities) {
                if (visible(e)) {
                    e.runFixedUpdate(dt);
                }
            }
        } finally {
            iterationDepth--;
            применить_изменения();
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void отрисовать(Холст холст) {
        Objects.requireNonNull(холст, "холст");
        iterationDepth++;
        try {
            List<Сущность> sorted = new ArrayList<>(entities.size());
            for (Сущность e : entities) {
                if (visible(e) && e.активна_в_иерархии()) {
                    sorted.add(e);
                }
            }
            sorted.sort(RENDER_ORDER);

            холст.сохранить();
            try {
                if (useCamera) {
                    camera.применить(холст);
                }
                for (Сущность e : sorted) {
                    if (!visible(e) || !e.активна_в_иерархии()) continue;
                    холст.сохранить();
                    try {
                        e.преобразование().применить_мировое(холст);
                        e.runRender(холст);
                    } finally {
                        холст.восстановить();
                    }
                }
            } finally {
                холст.восстановить();
            }
        } finally {
            iterationDepth--;
            применить_изменения();
        }
    }

    public void очистить() {
        timers.очистить();
        invalidateIndex();
        for (Сущность e : List.copyOf(entities)) {
            удалить(e);
        }
        if (iterationDepth == 0) {
            for (Сущность e : List.copyOf(pendingAdd)) {
                e.disposeNow();
            }
            pendingAdd.clear();
            pendingRemove.clear();
            entities.clear();
        }
    }
}
