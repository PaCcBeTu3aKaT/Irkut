package иркут.история;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Составное действие, объединяющее несколько шагов в одну операцию отмены/повтора.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.история")
public final class ГруппаДействий implements ДействиеИстории {
    private final String title;
    private final List<ДействиеИстории> actions = new ArrayList<>();

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public ГруппаДействий(String название) {
        this.title = Objects.requireNonNull(название, "название");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ГруппаДействий создать(String название) {
        return new ГруппаДействий(название);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ГруппаДействий добавить(ДействиеИстории действие) {
        actions.add(Objects.requireNonNull(действие, "действие"));
        return this;
    }

    public int размер() { return actions.size(); }
    @Override public long оценка_байтов() { long n=1;for(var a:actions){long w=a.оценка_байтов();if(w<0)throw new IllegalArgumentException("Отрицательная оценка");n=Math.addExact(n,w);}return n; }
    public boolean пустая() { return actions.isEmpty(); }

    @Override
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String название() { return title; }

    @Override
    public void выполнить() {
        int executed = 0;
        try {
            for (ДействиеИстории a : actions) {
                a.выполнить();
                executed++;
            }
        } catch (RuntimeException err) {
            for (int i = executed - 1; i >= 0; i--) {
                try {
                    actions.get(i).отменить();
                } catch (RuntimeException rollback) {
                    if (rollback != err) err.addSuppressed(rollback);
                }
            }
            throw err;
        }
    }

    @Override
    public void отменить() {
        int i = actions.size() - 1;
        try {
            for (; i >= 0; i--) actions.get(i).отменить();
        } catch (RuntimeException err) {
            for (int j = i + 1; j < actions.size(); j++) {
                try { actions.get(j).выполнить(); }
                catch (RuntimeException rollback) { if (rollback != err) err.addSuppressed(rollback); }
            }
            throw err;
        }
    }
}
