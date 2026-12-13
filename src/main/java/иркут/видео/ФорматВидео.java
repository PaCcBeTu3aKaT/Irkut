package иркут.видео;
import иркут.рантайм.IrkutMetadata;
import иркут.изображения.*;
import иркут.звук.*;
import java.io.*;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class ФорматВидео {
 private final int w,h;private final ЧастотаКадров fps;
 public ФорматВидео(int w,int h,ЧастотаКадров fps){if(w<=0||h<=0||(long)w*h>Изображение.МАКСИМУМ_ПИКСЕЛЕЙ)throw new IllegalArgumentException("Размер видео");this.w=w;this.h=h;this.fps=Objects.requireNonNull(fps);}
 public int ширина(){return w;} public int высота(){return h;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ЧастотаКадров частота(){return fps;} public int байтов_в_кадре(){return Math.multiplyExact(Math.multiplyExact(w,h),4);}
 @Override public boolean equals(Object o){return o instanceof ФорматВидео f&&f.w==w&&f.h==h&&f.fps.equals(fps);} @Override public int hashCode(){return Objects.hash(w,h,fps);}
}
