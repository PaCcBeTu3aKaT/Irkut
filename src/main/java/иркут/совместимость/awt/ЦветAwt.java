package иркут.совместимость.awt;

import иркут.цвета.Цвет;
import иркут.рантайм.IrkutMetadata;
import java.awt.Color;
import java.awt.Graphics;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.совместимость.awt")
public final class ЦветAwt {
    private ЦветAwt(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static Color в_awt(Цвет c){return new Color(c.красный(),c.зелёный(),c.синий(),c.альфа());}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static Цвет из_awt(Color c){return Цвет.из_argb8888(c.getRGB());}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public static void установить(Graphics target,Цвет c){target.setColor(в_awt(c));}
}
