package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class Свойство<T> {
    private T value;private final Consumer<T> validator;private final UnaryOperator<T> normalize;private boolean notifying;private final List<Consumer<T>> listeners=new ArrayList<>();
    public Свойство(T value){this(value,x->{});}
    Свойство(T value,Consumer<T> validator){this(value,validator,x->x);}
    Свойство(T value,Consumer<T> validator,UnaryOperator<T> normalize){this.validator=Objects.requireNonNull(validator);this.normalize=Objects.requireNonNull(normalize);value=normalize.apply(Objects.requireNonNull(value));проверить(value);this.value=value;}
    void проверить(T x){validator.accept(Objects.requireNonNull(x));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public T значение(){return value;}
    public void значение(T x){x=normalize.apply(Objects.requireNonNull(x));проверить(x);if(Objects.equals(value,x))return;if(notifying)throw new IllegalStateException("Циклическое изменение свойства");value=x;notifying=true;RuntimeException failure=null;try{for(var listener:List.copyOf(listeners))try{listener.accept(x);}catch(RuntimeException ex){if(failure==null)failure=ex;else if(failure!=ex)failure.addSuppressed(ex);}}finally{notifying=false;}if(failure!=null)throw failure;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Подписка наблюдать(Consumer<T> listener){Objects.requireNonNull(listener);Consumer<T> entry=x->listener.accept(x);listeners.add(entry);return new Подписка(()->listeners.remove(entry));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Свойство<String> текстовое(String value){return new Свойство<>(value);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Свойство<Boolean> логическое(boolean value){return new Свойство<>(value);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Свойство<Double> числовое(double value){return new Свойство<>(value,x->{if(!Double.isFinite(x))throw new IllegalArgumentException("Конечное число");});}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Свойство<Integer> целочисленное(int value){return new Свойство<>(value);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static <T> Свойство<List<T>> списочное(List<T> value){return new Свойство<>(value,x->{},List::copyOf);}
}
