package иркут.игры;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Дескриптор запланированного игрового таймера.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public final class ИгровойТаймер {
    private final double interval;
    private final Runnable action;
    private double remaining;
    private int repeatsLeft;
    private boolean paused;
    private boolean cancelled;
    private boolean finished;

    ИгровойТаймер(double delay, double interval, int repeats, Runnable action) {
        this.interval = interval;
        this.remaining = delay;
        this.repeatsLeft = repeats;
        this.action = Objects.requireNonNull(action, "действие");
    }

    public boolean активен() {
        return !cancelled && !finished;
    }

    public boolean приостановлен() {
        return paused;
    }

    public boolean отменён() {
        return cancelled;
    }

    public boolean завершён() {
        return finished;
    }

    public double осталось() {
        return finished || cancelled ? 0.0 : Math.max(0.0, remaining);
    }

    public int осталось_повторов() {
        return repeatsLeft;
    }

    public void приостановить() {
        if (активен()) {
            paused = true;
        }
    }

    public void возобновить() {
        if (активен()) {
            paused = false;
        }
    }

    public void отменить() {
        cancelled = true;
    }

    boolean tick(double dt) {
        if (cancelled || finished || paused) {
            return false;
        }
        remaining -= dt;
        while (remaining <= 0.0 && !cancelled && !finished) {
            action.run();
            if (cancelled) {
                break;
            }
            if (repeatsLeft == 0) {
                finished = true;
                break;
            }
            if (repeatsLeft > 0) {
                repeatsLeft--;
                if (repeatsLeft == 0) {
                    finished = true;
                    break;
                }
            }
            remaining += interval;
        }
        return cancelled || finished;
    }
}
