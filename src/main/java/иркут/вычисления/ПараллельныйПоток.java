package иркут.вычисления;

import иркут.рантайм.IrkutMetadata;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Поток параллельной обработки данных с цепочками преобразований и фильтрации.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.вычисления")
public final class ПараллельныйПоток<T> {
    private final Stream<T> stream;

    private ПараллельныйПоток(Stream<T> stream) {
        this.stream = stream.parallel();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static <T> ПараллельныйПоток<T> из(Collection<T> коллекция) {
        Objects.requireNonNull(коллекция, "коллекция");
        return new ПараллельныйПоток<>(коллекция.parallelStream());
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ПараллельныйПоток<T> фильтровать(Predicate<? super T> условие) {
        Objects.requireNonNull(условие, "условие");
        return new ПараллельныйПоток<>(stream.filter(условие));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public <R> ПараллельныйПоток<R> преобразовать(Function<? super T, ? extends R> функция) {
        Objects.requireNonNull(функция, "функция");
        return new ПараллельныйПоток<>(stream.map(функция));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public ПараллельныйПоток<T> сортировать(Comparator<? super T> компаратор) {
        Objects.requireNonNull(компаратор, "компаратор");
        return new ПараллельныйПоток<>(stream.sorted(компаратор));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public ПараллельныйПоток<T> ограничить(long максимум) {
        if (максимум < 0) {
            throw new IllegalArgumentException("Отрицательный лимит: " + максимум);
        }
        return new ПараллельныйПоток<>(stream.limit(максимум));
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public List<T> в_список() {
        return stream.toList();
    }

    public long количество() {
        return stream.count();
    }

    public T первый() {
        return stream.findFirst().orElse(null);
    }
}
