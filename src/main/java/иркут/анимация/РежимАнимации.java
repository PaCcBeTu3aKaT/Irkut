package иркут.анимация;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.анимация")
public enum РежимАнимации { ОДИН_РАЗ("один_раз"), ЦИКЛ("цикл"), ТУДА_ОБРАТНО("туда_обратно");
    private final String name; РежимАнимации(String name){this.name=name;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String имя(){return name;}
}
