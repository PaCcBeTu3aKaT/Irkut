package иркут.игры;

import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.util.function.*;

/** Упорядоченные игровые системы. Изменения регистрации действуют со следующего прохода. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public final class СистемаКомпонентов {
    private record Entry(String name, int order, BiConsumer<Мир, ВремяКадра> update, ObjDoubleConsumer<Мир> fixed) {}
    private final Map<String, Entry> entries = new LinkedHashMap<>();
    private boolean running;
    private void add(Entry e) {
        Objects.requireNonNull(e.name());
        if (e.name().isBlank() || entries.containsKey(e.name())) throw new IllegalArgumentException("Недопустимое или повторное имя системы");
        entries.put(e.name(), e);
    }
    public void добавить(String имя, int порядок, BiConsumer<Мир, ВремяКадра> действие) { add(new Entry(имя, порядок, Objects.requireNonNull(действие), null)); }
    public void добавить_фиксированную(String имя, int порядок, ObjDoubleConsumer<Мир> действие) { add(new Entry(имя, порядок, null, Objects.requireNonNull(действие))); }
    public boolean удалить(String имя) { return entries.remove(имя) != null; }
    public int количество() { return entries.size(); }
    public void очистить() { entries.clear(); }
    void run(Мир world, ВремяКадра time, double step) {
        if (running) throw new IllegalStateException("Повторный вход в игровые системы");
        running = true;
        try {
            var snapshot = new ArrayList<>(entries.values());
            snapshot.sort(Comparator.comparingInt(Entry::order));
            for (var e : snapshot) {
                if (time != null && e.update() != null) e.update().accept(world, time);
                if (time == null && e.fixed() != null) e.fixed().accept(world, step);
            }
        } finally { running = false; }
    }
}
