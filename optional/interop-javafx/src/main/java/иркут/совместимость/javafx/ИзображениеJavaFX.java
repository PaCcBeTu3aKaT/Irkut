package иркут.совместимость.javafx;
import иркут.рантайм.IrkutMetadata;
import иркут.изображения.Изображение;
import javafx.scene.image.*;
public final class ИзображениеJavaFX {
    private ИзображениеJavaFX(){}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static WritableImage в_javafx(Изображение src){WritableImage out=new WritableImage(src.ширина(),src.высота());out.getPixelWriter().setPixels(0,0,src.ширина(),src.высота(),PixelFormat.getIntArgbInstance(),src.в_argb(),0,src.ширина());return out;}
    @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull")
    public static Изображение из_javafx(Image src){double w=src.getWidth(),h=src.getHeight();if(!(w>=1&&h>=1&&w==Math.rint(w)&&h==Math.rint(h)&&w*h<=Изображение.МАКСИМУМ_ПИКСЕЛЕЙ)||src.getPixelReader()==null)throw new IllegalArgumentException("Изображение недоступно");int[] data=new int[(int)(w*h)];src.getPixelReader().getPixels(0,0,(int)w,(int)h,PixelFormat.getIntArgbInstance(),data,0,(int)w);return Изображение.из_argb((int)w,(int)h,data);}
}
