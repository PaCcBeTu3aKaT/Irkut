package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.цвета.*;
import иркут.ввод.Клавиша;
/** Точное сочетание основной клавиши и четырёх модификаторов. */
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class ГорячаяКлавиша {
    private final Клавиша key;private final boolean ctrl,shift,alt,meta;
    public ГорячаяКлавиша(Клавиша клавиша,boolean контроль,boolean сдвиг,boolean альт,boolean мета){key=Objects.requireNonNull(клавиша);if(key==Клавиша.НЕИЗВЕСТНАЯ||key==Клавиша.КОНТРОЛЬ||key==Клавиша.СДВИГ||key==Клавиша.АЛЬТ||key==Клавиша.МЕТА)throw new IllegalArgumentException("Основная клавиша");ctrl=контроль;shift=сдвиг;alt=альт;meta=мета;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ГорячаяКлавиша контроль(Клавиша клавиша){return new ГорячаяКлавиша(клавиша,true,false,false,false);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Клавиша клавиша(){return key;}
    public boolean контроль(){return ctrl;}public boolean сдвиг(){return shift;}public boolean альт(){return alt;}public boolean мета(){return meta;}
    @Override public boolean equals(Object x){return x instanceof ГорячаяКлавиша h&&key==h.key&&ctrl==h.ctrl&&shift==h.shift&&alt==h.alt&&meta==h.meta;}
    @Override public int hashCode(){return Objects.hash(key,ctrl,shift,alt,meta);}
}
