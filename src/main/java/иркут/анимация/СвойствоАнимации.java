package иркут.анимация;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.анимация")
public enum СвойствоАнимации { Х("х"), У("у"), МАСШТАБ_Х("масштаб_х"), МАСШТАБ_У("масштаб_у"), ПОВОРОТ("поворот"), НЕПРОЗРАЧНОСТЬ("непрозрачность"), ЦВЕТ("цвет");
    private final String name; СвойствоАнимации(String name){this.name=name;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String имя(){return name;}
}
