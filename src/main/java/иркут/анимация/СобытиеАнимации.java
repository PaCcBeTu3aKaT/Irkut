package иркут.анимация;
import иркут.рантайм.IrkutMetadata;
import java.util.*;
import иркут.цвета.Цвет;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.анимация")
public final class СобытиеАнимации {
    private final String имя;
    private final double время;
    public СобытиеАнимации(String имя,double время){if(Objects.requireNonNull(имя).isBlank())throw new IllegalArgumentException("Пустое имя события");this.имя=имя;this.время=Плавность.time(время);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String имя(){return имя;}
    public double время(){return время;}
}
