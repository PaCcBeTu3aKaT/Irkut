package иркут.вычисления;

import иркут.рантайм.IrkutMetadata;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BinaryOperator;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * Утилиты параллельной обработки коллекций и диапазонов на пуле вычислений.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.вычисления")
public final class ПараллельныеВычисления {
    private ПараллельныеВычисления() {}

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static <T, R> List<R> преобразовать(List<T> элементы, Function<? super T, ? extends R> функция) {
        Objects.requireNonNull(элементы, "элементы");
        Objects.requireNonNull(функция, "функция");
        return элементы.parallelStream().<R>map(функция).toList();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    public static <T> List<T> фильтровать(List<T> элементы, Predicate<? super T> условие) {
        Objects.requireNonNull(элементы, "элементы");
        Objects.requireNonNull(условие, "условие");
        return элементы.parallelStream().filter(условие).toList();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static <T> T свернуть(List<T> элементы, T начальное, BinaryOperator<T> объединитель) {
        Objects.requireNonNull(элементы, "элементы");
        Objects.requireNonNull(объединитель, "объединитель");
        return элементы.parallelStream().reduce(начальное, объединитель);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static void диапазон(int от, int до, IntConsumer действие) {
        Objects.requireNonNull(действие, "действие");
        if (до <= от) {
            return;
        }
        IntStream.range(от, до).parallel().forEach(действие);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    public static <T> void по_частям(List<T> элементы, int размер_пакета, Consumer<List<T>> обработчик) {
        Objects.requireNonNull(элементы, "элементы");
        Objects.requireNonNull(обработчик, "обработчик");
        if (размер_пакета < 1) {
            throw new IllegalArgumentException("Размер пакета должен быть >= 1: " + размер_пакета);
        }
        if (элементы.isEmpty()) {
            return;
        }
        List<List<T>> chunks = new ArrayList<>();
        for (int i = 0; i < элементы.size(); i += размер_пакета) {
            chunks.add(List.copyOf(элементы.subList(i, Math.min(элементы.size(), i + размер_пакета))));
        }
        chunks.parallelStream().forEach(обработчик);
    }
}
