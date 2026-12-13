package иркут.изображения;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.изображения")
public final class Пиксель {
    private final int x,y; private final Цвет c;
    public Пиксель(int x,int y,Цвет color){this.x=x;this.y=y;c=java.util.Objects.requireNonNull(color);}
    private int x(){return x;} private int y(){return y;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Цвет цвет(){return c;}
    

    public int х(){return x();} public int у(){return y();}
}
