package иркут.службы;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BiConsumer;

/**
 * Оркестратор жизненного цикла служб приложения: топологический запуск по графу зависимостей,
 * откат при ошибке запуска, обратный порядок остановки и сбор проверок здоровья.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.службы")
public final class ДиспетчерСлужб implements AutoCloseable {
    private static final class Entry {
        final Служба служба;
        volatile СостояниеСлужбы состояние = СостояниеСлужбы.СОЗДАНА;
        volatile String ошибка = "";
        boolean active;
        Entry(Служба служба) { this.служба = служба; }
    }

    private final Map<String, Entry> реестр = new LinkedHashMap<>();
    private final List<BiConsumer<String, СостояниеСлужбы>> слушатели = new CopyOnWriteArrayList<>();
    private List<String> порядокЗапуска = List.of();
    private boolean busy;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public static ДиспетчерСлужб создать() {
        return new ДиспетчерСлужб();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public synchronized ДиспетчерСлужб зарегистрировать(Служба служба) {
        if (busy) throw new IllegalStateException("Диспетчер занят");
        Objects.requireNonNull(служба, "служба");
        String name = служба.имя();
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Имя службы не может быть пустым");
        if (реестр.containsKey(name)) throw new IllegalArgumentException("Служба уже зарегистрирована: " + name);
        реестр.put(name, new Entry(служба));
        return this;
    }

    public void при_смене_состояния(BiConsumer<String, СостояниеСлужбы> слушатель) {
        слушатели.add(Objects.requireNonNull(слушатель, "слушатель"));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public synchronized List<String> порядок_запуска() {
        return topologicalSort();
    }

    private List<String> topologicalSort() {
        Map<String, Integer> inDegree = new LinkedHashMap<>();
        Map<String, List<String>> dependents = new LinkedHashMap<>();
        for (var e : реестр.entrySet()) {
            inDegree.put(e.getKey(), 0);
            dependents.put(e.getKey(), new ArrayList<>());
        }
        for (var e : реестр.entrySet()) {
            String name = e.getKey();
            for (String dep : e.getValue().служба.зависимости()) {
                if (!реестр.containsKey(dep)) {
                    throw new IllegalStateException("Отсутствует зависимость '" + dep + "' для службы " + name);
                }
                if (dep.equals(name)) {
                    throw new IllegalStateException("Служба не может зависеть от самой себя: " + name);
                }
                dependents.get(dep).add(name);
                inDegree.put(name, inDegree.get(name) + 1);
            }
        }
        var q = new ArrayDeque<String>();
        for (var e : inDegree.entrySet()) {
            if (e.getValue() == 0) q.addLast(e.getKey());
        }
        List<String> order = new ArrayList<>(реестр.size());
        while (!q.isEmpty()) {
            String cur = q.removeFirst();
            order.add(cur);
            for (String next : dependents.get(cur)) {
                int deg = inDegree.get(next) - 1;
                inDegree.put(next, deg);
                if (deg == 0) q.addLast(next);
            }
        }
        if (order.size() != реестр.size()) {
            throw new IllegalStateException("Обнаружена циклическая зависимость между службами");
        }
        return List.copyOf(order);
    }

    /** Запускает все службы в порядке зависимостей. При сбое останавливает уже запущенные службы в обратном порядке. */
    public synchronized void запустить_все() {
        begin();
        try {
            List<String> order = topologicalSort();
            порядокЗапуска = order;
            List<String> started = new ArrayList<>();
            for (String name : order) {
                Entry entry = реестр.get(name);
                if (entry.состояние == СостояниеСлужбы.РАБОТАЕТ) continue;
                if (entry.active) throw new IllegalStateException("Сначала остановите аварийную службу: " + name);
            }
            for (String name : order) {
                Entry entry = реестр.get(name);
                if (entry.состояние == СостояниеСлужбы.РАБОТАЕТ) continue;
                entry.active = true;
                started.add(name);
                setState(name, entry, СостояниеСлужбы.ЗАПУСК);
                try {
                    entry.служба.запустить();
                    entry.ошибка = "";
                    setState(name, entry, СостояниеСлужбы.РАБОТАЕТ);
                } catch (RuntimeException | Error failure) {
                    entry.ошибка = failure.toString();
                    for (int i = started.size() - 1; i >= 0; i--) {
                        String prev = started.get(i);
                        try { stop(prev, реестр.get(prev)); }
                        catch (RuntimeException | Error ex) { if (failure != ex) failure.addSuppressed(ex); }
                    }
                    setState(name, entry, СостояниеСлужбы.СБОЙ);
                    throw failure;
                }
            }
        } finally { busy = false; }
    }

    public synchronized void остановить_все() {
        begin();
        try {
            Throwable failure = null;
            for (int i = порядокЗапуска.size() - 1; i >= 0; i--) {
                String name = порядокЗапуска.get(i);
                Entry e = реестр.get(name);
                if (!e.active) continue;
                try { stop(name, e); }
                catch (RuntimeException | Error ex) { if (failure == null) failure = ex; else if (failure != ex) failure.addSuppressed(ex); }
            }
            if (failure instanceof RuntimeException ex) throw ex;
            if (failure instanceof Error ex) throw ex;
        } finally { busy = false; }
    }

    private void begin() {
        if (busy) throw new IllegalStateException("Повторный вход в диспетчер");
        busy = true;
    }

    private void stop(String name, Entry entry) {
        setState(name, entry, СостояниеСлужбы.ОСТАНОВКА);
        try {
            entry.служба.остановить();
            entry.active = false;
            setState(name, entry, СостояниеСлужбы.ОСТАНОВЛЕНА);
        } catch (RuntimeException | Error ex) {
            entry.ошибка = ex.toString();
            setState(name, entry, СостояниеСлужбы.СБОЙ);
            throw ex;
        }
    }

    @Override
    public void close() {
        остановить_все();
    }

    private void setState(String name, Entry entry, СостояниеСлужбы next) {
        entry.состояние = next;
        for (var l : слушатели) {
            try { l.accept(name, next); } catch (RuntimeException ex) { System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING, "Ошибка слушателя службы", ex); }
        }
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public synchronized СостояниеСлужбы состояние(String имя) {
        Entry e = реестр.get(Objects.requireNonNull(имя, "имя"));
        if (e == null) throw new IllegalArgumentException("Неизвестная служба: " + имя);
        return e.состояние;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public synchronized String последняя_ошибка(String имя) {
        Entry e = реестр.get(Objects.requireNonNull(имя, "имя"));
        if (e == null) throw new IllegalArgumentException("Неизвестная служба: " + имя);
        return e.ошибка;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public synchronized Map<String, ЗдоровьеСлужбы> проверить_все() {
        Map<String, ЗдоровьеСлужбы> out = new LinkedHashMap<>();
        for (var e : реестр.entrySet()) {
            String name = e.getKey();
            Entry entry = e.getValue();
            if (entry.состояние != СостояниеСлужбы.РАБОТАЕТ) {
                out.put(name, ЗдоровьеСлужбы.сбой("Состояние: " + entry.состояние));
                continue;
            }
            try {
                out.put(name, Objects.requireNonNull(entry.служба.проверить_здоровье()));
            } catch (RuntimeException ex) {
                out.put(name, ЗдоровьеСлужбы.сбой("Ошибка проверки: " + ex.getMessage()));
            }
        }
        return Collections.unmodifiableMap(out);
    }

    public synchronized boolean все_исправны() {
        for (ЗдоровьеСлужбы h : проверить_все().values()) {
            if (!h.исправна()) return false;
        }
        return !реестр.isEmpty();
    }
}
