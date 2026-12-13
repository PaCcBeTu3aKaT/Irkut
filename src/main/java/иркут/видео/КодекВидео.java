package иркут.видео;
import иркут.рантайм.IrkutMetadata;
import иркут.изображения.*;
import иркут.звук.*;
import java.io.*;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public interface КодекВидео {
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") СведенияОВидео сведения(String путь)throws IOException;
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") ИсточникВидео декодировать(String путь,ЧастотаКадров частота)throws IOException;
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") ИсточникЗвука звук(String путь,ФорматЗвука формат)throws IOException;
 void кодировать(ИсточникВидео источник,String путь,РежимКодированияВидео режим)throws IOException;
}
