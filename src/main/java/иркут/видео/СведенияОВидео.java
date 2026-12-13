package иркут.видео;
import иркут.рантайм.IrkutMetadata;
import иркут.изображения.*;
import иркут.звук.*;
import java.io.*;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class СведенияОВидео {
 private final ФорматВидео format;private final String codec;private final double duration,start;private final boolean audio;
 public СведенияОВидео(ФорматВидео f,String codec,double duration,double start,boolean audio){if(!Double.isFinite(duration)||(duration<0&&duration!=-1)||!Double.isFinite(start))throw new IllegalArgumentException("Метаданные видео");format=Objects.requireNonNull(f);this.codec=Objects.requireNonNull(codec);this.duration=duration;this.start=start;this.audio=audio;}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public ФорматВидео формат(){return format;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String кодек(){return codec;} public double длительность(){return duration;} public double начало(){return start;} public boolean есть_звук(){return audio;}
}
