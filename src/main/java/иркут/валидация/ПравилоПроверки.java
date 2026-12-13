package иркут.валидация;

import иркут.рантайм.IrkutMetadata;
import java.util.List;
import java.util.Objects;

/**
 * Правило проверки значения поля.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.валидация")
@FunctionalInterface
public interface ПравилоПроверки<T> {
    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    void проверить(String поле, T значение, List<ОшибкаВалидации> ошибки);

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    default ПравилоПроверки<T> и(ПравилоПроверки<? super T> следующее) {
        Objects.requireNonNull(следующее, "следующее");
        return (поле, значение, ошибки) -> {
            this.проверить(поле, значение, ошибки);
            следующее.проверить(поле, значение, ошибки);
        };
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    static <T> ПравилоПроверки<T> при_наличии(ПравилоПроверки<? super T> правило) {
        Objects.requireNonNull(правило, "правило");
        return (поле, значение, ошибки) -> {
            if (значение != null) {
                правило.проверить(поле, значение, ошибки);
            }
        };
    }
}
