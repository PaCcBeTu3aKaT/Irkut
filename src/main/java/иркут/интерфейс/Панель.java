package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import иркут.изображения.*;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class Панель extends Контейнер {
    public Панель(){super(Компоновка.ВЕРТИКАЛЬНАЯ);}public Панель(Компоновка layout){super(layout);}public Панель(Компоновка layout,int columns){super(layout,columns);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Панель столбец(){return new Панель(Компоновка.ВЕРТИКАЛЬНАЯ);} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Панель строка(){return new Панель(Компоновка.ГОРИЗОНТАЛЬНАЯ);} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Панель сетка(int n){return new Панель(Компоновка.СЕТКА,n);} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Панель слои(){return new Панель(Компоновка.СЛОИ);}
}
