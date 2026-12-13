package иркут.игры;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
import java.util.function.Consumer;

/** Фабрика независимых сущностей. Настройщик создаёт новые компоненты для каждого экземпляра. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public final class ШаблонСущности {
    private final String name;
    private final Consumer<Сущность> setup;
    public ШаблонСущности(String имя, Consumer<Сущность> настройка) { name = Objects.requireNonNull(имя); setup = Objects.requireNonNull(настройка); }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Сущность создать() {
        var e = new Сущность(name);
        try {
            setup.accept(e);
            if (!e.жива() || e.в_мире() || e.родитель() != null) throw new IllegalStateException("Шаблон должен вернуть живую отдельную сущность");
            return e;
        } catch (RuntimeException | Error failure) {
            try { e.уничтожить(); } catch (RuntimeException | Error cleanup) { if (failure != cleanup) failure.addSuppressed(cleanup); }
            throw failure;
        }
    }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Сущность создать(Мир мир) { Objects.requireNonNull(мир); var e = создать(); мир.добавить(e); return e; }
}
