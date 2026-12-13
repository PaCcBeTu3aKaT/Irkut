package иркут.игры;

import иркут.рантайм.IrkutMetadata;
import java.util.Objects;
import иркут.события.БазовоеСобытие;

/** Именованное событие мира; полезная нагрузка может отсутствовать. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.игры")
public final class ИгровоеСобытие extends БазовоеСобытие {
    private final String name;
    private final Object data;
    public ИгровоеСобытие(String имя, Object источник, Object данные) { super(источник, false); name = Objects.requireNonNull(имя); if (name.isBlank()) throw new IllegalArgumentException("Пустое имя события"); data = данные; }
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String имя() { return name; }
    public Object данные() { return data; }
}
