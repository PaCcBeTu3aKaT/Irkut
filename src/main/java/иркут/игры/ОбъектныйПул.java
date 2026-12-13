package иркут.игры;

import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.util.function.*;

/** Ограниченный пул по идентичности объектов. Предназначен для одного потока. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public final class ОбъектныйПул<T> {
    private final int limit;
    private final Supplier<T> factory;
    private final Consumer<T> reset;
    private final ArrayDeque<T> idle = new ArrayDeque<>();
    private final Set<T> leased = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<T> known = Collections.newSetFromMap(new IdentityHashMap<>());
    private boolean callback;
    public ОбъектныйПул(int максимум, Supplier<T> фабрика, Consumer<T> сброс) {
        if (максимум < 1 || максимум > 1_000_000) throw new IllegalArgumentException("Недопустимый размер пула");
        limit = максимум; factory = Objects.requireNonNull(фабрика); reset = Objects.requireNonNull(сброс);
    }
    private void check() { if (callback) throw new IllegalStateException("Повторный вход в пул"); }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public T взять() {
        check(); T value = idle.pollFirst();
        if (value == null) {
            if (known.size() >= limit) throw new IllegalStateException("Пул исчерпан");
            callback = true;
            try { value = Objects.requireNonNull(factory.get()); } finally { callback = false; }
            if (!known.add(value)) throw new IllegalStateException("Фабрика вернула уже учтённый объект");
        }
        leased.add(value); return value;
    }
    public void вернуть(T объект) {
        check(); if (!leased.remove(объект)) throw new IllegalArgumentException("Объект не выдан пулом");
        callback = true;
        try { reset.accept(объект); } catch (RuntimeException | Error e) { known.remove(объект); throw e; } finally { callback = false; }
        idle.addFirst(объект);
    }
    public int выдано() { return leased.size(); }
    public int свободно() { return idle.size(); }
    public int вместимость() { return limit; }
    public void очистить_свободные() { check(); for (T value : idle) known.remove(value); idle.clear(); }
}
