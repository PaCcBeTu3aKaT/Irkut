package иркут.события;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Потокобезопасная шина событий с приоритетами, иерархической доставкой, одноразовыми подписками и отложенной очередью.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.события")
public final class ШинаСобытий {
    private static final class Слушатель {
        final long order;
        final Class<?> eventType;
        final ПриоритетСобытия priority;
        final boolean once;
        final boolean receiveCancelled;
        final Consumer<Object> handler;
        ПодпискаСобытий subscription;

        Слушатель(
                long order,
                Class<?> eventType,
                ПриоритетСобытия priority,
                boolean once,
                boolean receiveCancelled,
                Consumer<Object> handler) {
            this.order = order;
            this.eventType = eventType;
            this.priority = priority;
            this.once = once;
            this.receiveCancelled = receiveCancelled;
            this.handler = handler;
        }
    }

    private static final Comparator<Слушатель> ORDER =
            Comparator.<Слушатель>comparingInt(l -> l.priority.ordinal()).thenComparingLong(l -> l.order);

    private final AtomicLong seq = new AtomicLong(1);
    private final Map<Class<?>, CopyOnWriteArrayList<Слушатель>> listeners = new ConcurrentHashMap<>();
    private final ArrayDeque<Object> deferredQueue = new ArrayDeque<>();
    private final Object deferredLock = new Object();

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public <T> ПодпискаСобытий подписаться(Class<T> тип, Consumer<? super T> обработчик) {
        return подписаться(тип, ПриоритетСобытия.ОБЫЧНЫЙ, обработчик);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public <T> ПодпискаСобытий подписаться(Class<T> тип, ПриоритетСобытия приоритет, Consumer<? super T> обработчик) {
        return register(тип, приоритет, false, приоритет == ПриоритетСобытия.НАБЛЮДАТЕЛЬ, обработчик);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public <T> ПодпискаСобытий подписаться_один_раз(Class<T> тип, Consumer<? super T> обработчик) {
        return register(тип, ПриоритетСобытия.ОБЫЧНЫЙ, true, false, обработчик);
    }

    @SuppressWarnings("unchecked")
    private <T> ПодпискаСобытий register(
            Class<T> type,
            ПриоритетСобытия priority,
            boolean once,
            boolean receiveCancelled,
            Consumer<? super T> handler) {
        Objects.requireNonNull(type, "тип");
        Objects.requireNonNull(priority, "приоритет");
        Objects.requireNonNull(handler, "обработчик");

        Слушатель entry = new Слушатель(
                seq.getAndIncrement(),
                type,
                priority,
                once,
                receiveCancelled,
                (Consumer<Object>) handler
        );
        CopyOnWriteArrayList<Слушатель> list = listeners.computeIfAbsent(type, k -> new CopyOnWriteArrayList<>());
        ПодпискаСобытий sub = new ПодпискаСобытий(() -> list.remove(entry));
        entry.subscription = sub;
        list.add(entry);
        return sub;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public boolean опубликовать(Object событие) {
        Objects.requireNonNull(событие, "событие");
        List<Слушатель> matched = collectMatched(событие.getClass());
        if (matched.isEmpty()) {
            return !(событие instanceof Событие s && s.отменено());
        }
        matched.sort(ORDER);
        Событие ev = событие instanceof Событие s ? s : null;
        for (Слушатель listener : matched) {
            if (!listener.subscription.активна()) {
                continue;
            }
            if (ev != null && ev.отменено() && !listener.receiveCancelled) {
                continue;
            }
            if (listener.once) {
                listener.subscription.отписаться();
            }
            listener.handler.accept(событие);
        }
        return ev == null || !ev.отменено();
    }

    private List<Слушатель> collectMatched(Class<?> concreteType) {
        Set<Class<?>> hierarchy = new LinkedHashSet<>();
        collectTypes(concreteType, hierarchy);
        List<Слушатель> result = new ArrayList<>();
        for (Class<?> t : hierarchy) {
            CopyOnWriteArrayList<Слушатель> list = listeners.get(t);
            if (list != null && !list.isEmpty()) {
                result.addAll(list);
            }
        }
        return result;
    }

    private static void collectTypes(Class<?> type, Set<Class<?>> out) {
        if (type == null || type == Object.class || !out.add(type)) {
            return;
        }
        for (Class<?> iface : type.getInterfaces()) {
            collectTypes(iface, out);
        }
        collectTypes(type.getSuperclass(), out);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public void отложить(Object событие) {
        Objects.requireNonNull(событие, "событие");
        synchronized (deferredLock) {
            deferredQueue.addLast(событие);
        }
    }

    public int отложенных() {
        synchronized (deferredLock) {
            return deferredQueue.size();
        }
    }

    public int обработать_отложенные() {
        List<Object> batch;
        synchronized (deferredLock) {
            if (deferredQueue.isEmpty()) {
                return 0;
            }
            batch = new ArrayList<>(deferredQueue);
            deferredQueue.clear();
        }
        for (Object ev : batch) {
            опубликовать(ev);
        }
        return batch.size();
    }

    public int подписчиков(Class<?> тип) {
        Objects.requireNonNull(тип, "тип");
        CopyOnWriteArrayList<Слушатель> list = listeners.get(тип);
        return list == null ? 0 : list.size();
    }

    public void очистить() {
        for (CopyOnWriteArrayList<Слушатель> list : listeners.values()) {
            for (Слушатель s : list) {
                s.subscription.отписаться();
            }
            list.clear();
        }
        listeners.clear();
        synchronized (deferredLock) {
            deferredQueue.clear();
        }
    }
}
