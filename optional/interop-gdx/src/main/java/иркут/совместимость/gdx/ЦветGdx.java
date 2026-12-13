package иркут.совместимость.gdx;

import иркут.цвета.Цвет;
import иркут.рантайм.IrkutMetadata;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.Sprite;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.совместимость.gdx")
public final class ЦветGdx {
    private ЦветGdx(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static Color в_gdx(Цвет c){return new Color(c.красный_нормализованный(),c.зелёный_нормализованный(),c.синий_нормализованный(),c.альфа_нормализованная());}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull;params=nonnull")
    public static Цвет из_gdx(Color c){return Цвет.из_нормализованного(c.r,c.g,c.b,c.a);}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public static void установить(Color target,Цвет c){target.set(c.красный_нормализованный(),c.зелёный_нормализованный(),c.синий_нормализованный(),c.альфа_нормализованная());}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public static void установить(Batch target,Цвет c){target.setColor(c.красный_нормализованный(),c.зелёный_нормализованный(),c.синий_нормализованный(),c.альфа_нормализованная());}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public static void установить(Sprite target,Цвет c){target.setColor(c.красный_нормализованный(),c.зелёный_нормализованный(),c.синий_нормализованный(),c.альфа_нормализованная());}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="params=nonnull")
    public static void установить(ShapeRenderer target,Цвет c){target.setColor(c.красный_нормализованный(),c.зелёный_нормализованный(),c.синий_нормализованный(),c.альфа_нормализованная());}
}
