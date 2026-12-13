package иркут.история;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;

/**
 * Простое обратимое действие на основе пары обработчиков выполнения и отката.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.история")
public final class ФункциональноеДействие implements ДействиеИстории {
    private final String title;
    private final Runnable redo;
    private final Runnable undo;

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public ФункциональноеДействие(String название, Runnable выполнить, Runnable отменить) {
        this.title = Objects.requireNonNull(название, "название");
        this.redo = Objects.requireNonNull(выполнить, "выполнить");
        this.undo = Objects.requireNonNull(отменить, "отменить");
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static ФункциональноеДействие создать(String название, Runnable выполнить, Runnable отменить) {
        return new ФункциональноеДействие(название, выполнить, отменить);
    }

    @Override
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String название() {
        return title;
    }

    @Override
    public void выполнить() {
        redo.run();
    }

    @Override
    public void отменить() {
        undo.run();
    }
}
