package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class СвязьДанных implements AutoCloseable {
    private final List<Подписка> subscriptions=new ArrayList<>();private boolean active=true,busy;
    private СвязьДанных(){}
    public boolean активна(){return active;}
    public void отключить(){if(active){active=false;for(var p:subscriptions)p.отключить();subscriptions.clear();}}
    @Override public void close(){отключить();}
    private void update(Runnable r){if(!active||busy)return;busy=true;try{r.run();}catch(RuntimeException ex){отключить();throw ex;}finally{busy=false;}}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static <T> СвязьДанных односторонняя(Свойство<T> target,Свойство<T> source){return с_преобразованием(target,source,x->x);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static <S,T> СвязьДанных с_преобразованием(Свойство<T> target,Свойство<S> source,Function<S,T> convert){Objects.requireNonNull(target);Objects.requireNonNull(source);Objects.requireNonNull(convert);if(target==source)throw new IllegalArgumentException("Связь с собой");target.значение(convert.apply(source.значение()));var link=new СвязьДанных();link.subscriptions.add(source.наблюдать(x->link.update(()->target.значение(convert.apply(x)))));return link;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static <T> СвязьДанных двусторонняя(Свойство<T> first,Свойство<T> second){Objects.requireNonNull(first);Objects.requireNonNull(second);if(first==second)throw new IllegalArgumentException("Связь с собой");first.значение(second.значение());var link=new СвязьДанных();link.subscriptions.add(first.наблюдать(x->link.update(()->second.значение(x))));link.subscriptions.add(second.наблюдать(x->link.update(()->first.значение(x))));return link;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static <A,B,T> СвязьДанных с_вычислением(Свойство<T> target,Свойство<A> first,Свойство<B> second,BiFunction<A,B,T> function){Objects.requireNonNull(target);Objects.requireNonNull(first);Objects.requireNonNull(second);Objects.requireNonNull(function);if(target==first||target==second)throw new IllegalArgumentException("Связь с собой");Runnable calculate=()->target.значение(function.apply(first.значение(),second.значение()));calculate.run();var link=new СвязьДанных();link.subscriptions.add(first.наблюдать(x->link.update(calculate)));if(first!=second)link.subscriptions.add(second.наблюдать(x->link.update(calculate)));return link;}
}
