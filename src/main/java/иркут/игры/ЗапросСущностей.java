package иркут.игры;

import иркут.рантайм.IrkutMetadata;
import java.util.*;

/** Изменяемый фильтр сущностей; результат является неизменяемым снимком. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public final class ЗапросСущностей {
    final Set<Class<? extends Компонент>> required = new LinkedHashSet<>();
    final Set<Class<? extends Компонент>> excluded = new LinkedHashSet<>();
    private String tag;
    private boolean activeOnly = true;
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ЗапросСущностей с(Class<? extends Компонент> тип) { required.add(Objects.requireNonNull(тип)); return this; }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ЗапросСущностей без(Class<? extends Компонент> тип) { excluded.add(Objects.requireNonNull(тип)); return this; }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ЗапросСущностей тег(String тег) { tag = Objects.requireNonNull(тег); return this; }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ЗапросСущностей любой_тег() { tag = null; return this; }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ЗапросСущностей только_активные(boolean значение) { activeOnly = значение; return this; }
    boolean matches(Сущность e) {
        if (!e.жива() || activeOnly && !e.активна_в_иерархии() || tag != null && !tag.equals(e.тег())) return false;
        for (var t : required) if (!e.есть_компонент(t)) return false;
        for (var t : excluded) if (e.есть_компонент(t)) return false;
        return true;
    }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<Сущность> выполнить(Мир мир) { return Objects.requireNonNull(мир).выбрать(this); }
}
