package иркут.память;

import java.util.IdentityHashMap;
import java.util.Objects;
import java.util.function.Supplier;
import иркут.рантайм.IrkutMetadata;

public final class Пул<T> {
    private final Object[] items;
    private final int[] free;
    private final boolean[] borrowed;
    private final IdentityHashMap<T,Integer> indices;
    private int available;

    public Пул(int ёмкость, Supplier<? extends T> фабрика) {
        if(ёмкость<0) throw new IllegalArgumentException("Отрицательная ёмкость");
        Objects.requireNonNull(фабрика);
        items=new Object[ёмкость]; free=new int[ёмкость]; borrowed=new boolean[ёмкость]; indices=new IdentityHashMap<>(ёмкость);
        for(int i=0;i<ёмкость;i++) {
            T item=Objects.requireNonNull(фабрика.get());
            if(indices.put(item,i)!=null) throw new IllegalArgumentException("Фабрика вернула один объект повторно");
            items[i]=item; free[i]=i;
        }
        available=ёмкость;
    }
    public int ёмкость() {return items.length;}
    public int свободно() {return available;}
    @IrkutMetadata(compilerVersion=иркут.рантайм.IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    @SuppressWarnings("unchecked")
    public T взять() {
        if(available==0) throw new IllegalStateException("Пул исчерпан");
        int i=free[--available]; borrowed[i]=true; return (T)items[i];
    }
    public void освободить(T объект) {
        Integer i=indices.get(объект);
        if(i==null || !borrowed[i]) throw new IllegalArgumentException("Объект не выдан этим пулом или уже возвращён");
        borrowed[i]=false; free[available++]=i;
    }
    public void сбросить() {
        if(available!=items.length) throw new IllegalStateException("Нельзя сбросить пул с выданными объектами");
        for(int i=0;i<free.length;i++) free[i]=i;
    }
}
