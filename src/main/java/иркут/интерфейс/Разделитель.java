package иркут.интерфейс;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import иркут.изображения.*;
import java.util.*;
import java.util.function.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.интерфейс")
public final class Разделитель extends Элемент {private final boolean vertical;public Разделитель(){this(false);}public Разделитель(boolean vertical){this.vertical=vertical;}public boolean вертикальный(){return vertical;}}
