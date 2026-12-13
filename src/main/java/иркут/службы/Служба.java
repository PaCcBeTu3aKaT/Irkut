package иркут.службы;

import иркут.рантайм.IrkutMetadata;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

/** Контракт управляемой фоновой или прикладной службы с явными зависимостями запуска и проверкой здоровья. */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.службы")
public interface Служба {
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    String имя();

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    default List<String> зависимости() {
        return List.of();
    }

    void запустить();

    void остановить();

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    default ЗдоровьеСлужбы проверить_здоровье() {
        return ЗдоровьеСлужбы.исправна("Работает");
    }

    /** Удобная фабрика функциональной службы без зависимостей. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    static Служба простая(String имя, Runnable старт, Runnable стоп) {
        return с_зависимостями(имя, List.of(), старт, стоп, () -> ЗдоровьеСлужбы.исправна("Работает"));
    }

    /** Создаёт службу с указанным списком имён-зависимостей и проверкой состояния. */
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    static Служба с_зависимостями(
            String имя,
            List<String> зависимости,
            Runnable старт,
            Runnable стоп,
            Supplier<ЗдоровьеСлужбы> проверка) {
        if (имя == null || имя.isBlank()) throw new IllegalArgumentException("Имя службы не может быть пустым");
        List<String> deps = List.copyOf(Objects.requireNonNull(зависимости, "зависимости"));
        Objects.requireNonNull(старт, "старт");
        Objects.requireNonNull(стоп, "стоп");
        Objects.requireNonNull(проверка, "проверка");
        return new Служба() {
            @Override public String имя() { return имя; }
            @Override public List<String> зависимости() { return deps; }
            @Override public void запустить() { старт.run(); }
            @Override public void остановить() { стоп.run(); }
            @Override public ЗдоровьеСлужбы проверить_здоровье() { return Objects.requireNonNull(проверка.get()); }
        };
    }
}
