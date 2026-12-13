package иркут.игры;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Покадровый планировщик отложенных и периодических игровых задач.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public final class ПланировщикЗадач {
    private final List<ИгровойТаймер> timers = new ArrayList<>();
    private final List<ИгровойТаймер> pending = new ArrayList<>();
    private boolean updating;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ИгровойТаймер через(double задержка, Runnable действие) {
        double delay = Прямоугольник.неотрицательное(задержка, "задержка");
        Objects.requireNonNull(действие, "действие");
        return register(new ИгровойТаймер(delay, 0.0, 0, действие));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ИгровойТаймер каждые(double интервал, Runnable действие) {
        double period = Прямоугольник.положительное(интервал, "интервал");
        Objects.requireNonNull(действие, "действие");
        return register(new ИгровойТаймер(period, period, -1, действие));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ИгровойТаймер повторить(double интервал, int количество, Runnable действие) {
        double period = Прямоугольник.положительное(интервал, "интервал");
        if (количество < 1) {
            throw new IllegalArgumentException("Ожидается количество >= 1: " + количество);
        }
        Objects.requireNonNull(действие, "действие");
        return register(new ИгровойТаймер(period, period, количество, действие));
    }

    private ИгровойТаймер register(ИгровойТаймер timer) {
        if (updating) {
            pending.add(timer);
        } else {
            timers.add(timer);
        }
        return timer;
    }

    public void обновить(double дельта) {
        double dt = Прямоугольник.неотрицательное(дельта, "дельта");
        if (timers.isEmpty() && pending.isEmpty()) {
            return;
        }
        updating = true;
        try {
            for (ИгровойТаймер timer : timers) {
                timer.tick(dt);
            }
        } finally {
            updating = false;
            timers.removeIf(t -> !t.активен());
            if (!pending.isEmpty()) {
                timers.addAll(pending);
                pending.clear();
                timers.removeIf(t -> !t.активен());
            }
        }
    }

    public int активных() {
        int count = 0;
        for (ИгровойТаймер t : timers) {
            if (t.активен()) {
                count++;
            }
        }
        for (ИгровойТаймер t : pending) {
            if (t.активен()) {
                count++;
            }
        }
        return count;
    }

    public void очистить() {
        for (ИгровойТаймер t : timers) {
            t.отменить();
        }
        for (ИгровойТаймер t : pending) {
            t.отменить();
        }
        if (!updating) {
            timers.clear();
            pending.clear();
        }
    }
}
