package иркут.совместимость.gdx;
import иркут.рантайм.IrkutMetadata;
import иркут.изображения.Изображение;
import com.badlogic.gdx.graphics.Pixmap;
public final class ИзображениеGdx {
    private ИзображениеGdx(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Pixmap в_gdx(Изображение src){Pixmap p=new Pixmap(src.ширина(),src.высота(),Pixmap.Format.RGBA8888);try{p.getPixels().duplicate().clear().put(src.в_rgba());return p;}catch(RuntimeException|Error e){p.dispose();throw e;}}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Изображение из_gdx(Pixmap src){int w=src.getWidth(),h=src.getHeight();if(w<=0||h<=0||(long)w*h>Изображение.МАКСИМУМ_ПИКСЕЛЕЙ)throw new IllegalArgumentException("Размер Pixmap");int[] a=new int[w*h];for(int y=0;y<h;y++)for(int x=0;x<w;x++)a[y*w+x]=Integer.rotateRight(src.getPixel(x,y),8);return Изображение.из_argb(w,h,a);}
}
