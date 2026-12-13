package иркут.графика;
import иркут.рантайм.IrkutMetadata;
import иркут.цвета.*;
import java.awt.*;
import java.awt.geom.*;
import иркут.изображения.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.графика")
public final class Шрифт {
    private final Font font;
    public Шрифт(String family,double size,boolean bold,boolean italic){if(!(size>0&&size<=Float.MAX_VALUE&&(float)size>0))throw new IllegalArgumentException("Размер шрифта");font=new Font(java.util.Objects.requireNonNull(family),(bold?Font.BOLD:0)|(italic?Font.ITALIC:0),1).deriveFont((float)size);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Шрифт создать(String family,double size){return new Шрифт(family,size,false,false);}
    
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static Шрифт без_засечек(double size){return создать("SansSerif",size);}
    
    Font awt(){return font;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String семейство(){return font.getFamily(java.util.Locale.ROOT);}
    
    public double размер(){return font.getSize2D();}
}
