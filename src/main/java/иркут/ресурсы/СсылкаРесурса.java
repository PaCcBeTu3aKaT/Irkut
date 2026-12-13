package иркут.ресурсы;

import иркут.рантайм.IrkutMetadata;
import java.util.NoSuchElementException;
import java.util.Objects;

/**
 * Ссылка на управляемый ресурс со сведениями о состоянии загрузки и счётчике ссылок.
 */
@IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, module = "иркут.ресурсы")
public final class СсылкаРесурса<T> {
    private final String path;
    private final Class<T> type;
    private volatile СостояниеРесурса state = СостояниеРесурса.НЕ_ЗАГРУЖЕН;
    private volatile T value;
    private volatile Throwable error;
    private volatile int refCount;
    private volatile long generation;

    СсылкаРесурса(Class<T> type, String path) {
        this.type = Objects.requireNonNull(type);
        this.path = Objects.requireNonNull(path);
    }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public String путь() { return path; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public Class<T> тип() { return type; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public СостояниеРесурса состояние() { return state; }

    /** Номер успешно опубликованной версии значения в пределах этой ссылки. */
    public long версия(){return generation;}
    public int счётчик_ссылок() { return refCount; }
    public Throwable ошибка() { return error; }
    public T найти() { return value; }

    @IrkutMetadata(compilerVersion = IrkutMetadata.CURRENT_COMPILER_VERSION, nullability = "return=nonnull")
    public T получить() {
        T current = value;
        if (current == null || state != СостояниеРесурса.ГОТОВ) {
            throw new NoSuchElementException("Ресурс не готов: " + path + " (" + state + ")");
        }
        return current;
    }

    void setLoading() {
        this.state = СостояниеРесурса.ЗАГРУЖАЕТСЯ;
        this.error = null;
    }

    void setReady(T value) {
        this.value = Objects.requireNonNull(value);
        this.error = null;
        this.generation++;
        this.state = СостояниеРесурса.ГОТОВ;
    }

    void setError(Throwable error) {
        this.value = null;
        this.error = error;
        this.state = СостояниеРесурса.ОШИБКА;
    }

    void setUnloaded() {
        this.value = null;
        this.error = null;
        this.refCount = 0;
        this.state = СостояниеРесурса.ВЫГРУЖЕН;
    }

    int incrementRefs() {
        return ++refCount;
    }

    int decrementRefs() {
        if (refCount > 0) {
            refCount--;
        }
        return refCount;
    }
}
