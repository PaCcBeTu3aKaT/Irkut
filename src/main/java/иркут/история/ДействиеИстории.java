package иркут.история;

import иркут.рантайм.IrkutMetadata;

/**
 * Обратимое действие (команда) с поддержкой отмены, повтора и опционального объединения подряд идущих правок.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.история")
public interface ДействиеИстории {
    void выполнить();

    void отменить();

    /** Оценка удерживаемых действием данных; переопределяется владельцем ресурса. */
    default long оценка_байтов() { return 1; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    default String название() {
        return getClass().getSimpleName();
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "params=nonnull")
    default boolean может_объединить(ДействиеИстории следующее) {
        return false;
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull;params=nonnull")
    default ДействиеИстории объединить(ДействиеИстории следующее) {
        throw new UnsupportedOperationException("Объединение не поддерживается");
    }
}
