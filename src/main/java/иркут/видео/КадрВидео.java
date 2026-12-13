package иркут.видео;
import иркут.рантайм.IrkutMetadata;
import иркут.изображения.*;
import иркут.звук.*;
import java.io.*;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class КадрВидео {
 private final long index;private final double time;private final Изображение image;
 public КадрВидео(long index,double time,Изображение image){if(index<0||!Double.isFinite(time)||time<0)throw new IllegalArgumentException("Метка кадра");this.index=index;this.time=time;this.image=Objects.requireNonNull(image).копия();}
 public long номер(){return index;} public double время(){return time;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public Изображение изображение(){return image.копия();}
 public int ширина(){return image.ширина();} public int высота(){return image.высота();}
 public void рисовать(иркут.графика.Холст холст,double x,double y,double w,double h){холст.рисовать_изображение(image,x,y,w,h);}
 public void показать(иркут.интерфейс.ИзображениеИнтерфейса элемент){элемент.изображение(image);}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public byte[] в_rgba(){return image.в_rgba();}
}
