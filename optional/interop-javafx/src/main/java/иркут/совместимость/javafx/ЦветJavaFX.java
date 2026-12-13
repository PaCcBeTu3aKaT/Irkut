package иркут.совместимость.javafx;

import иркут.цвета.Цвет;
import иркут.рантайм.IrkutMetadata;
import javafx.scene.paint.Color;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.shape.Shape;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.совместимость.javafx")
public final class ЦветJavaFX {
    private ЦветJavaFX(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static Color в_javafx(Цвет c){return Color.rgb(c.красный(),c.зелёный(),c.синий(),c.альфа()/255d);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static Цвет из_javafx(Color c){return Цвет.из_нормализованного(c.getRed(),c.getGreen(),c.getBlue(),c.getOpacity());}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public static void заливка(GraphicsContext target,Цвет c){target.setFill(в_javafx(c));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public static void контур(GraphicsContext target,Цвет c){target.setStroke(в_javafx(c));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public static void заливка(Shape target,Цвет c){target.setFill(в_javafx(c));}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public static void контур(Shape target,Цвет c){target.setStroke(в_javafx(c));}
}
