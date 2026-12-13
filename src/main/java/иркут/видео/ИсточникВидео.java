package иркут.видео;
import иркут.рантайм.IrkutMetadata;
import иркут.изображения.*;
import иркут.звук.*;
import java.io.*;
import java.util.*;
@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public interface ИсточникВидео extends AutoCloseable {
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") ФорматВидео формат();
 boolean следующий() throws IOException;
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") КадрВидео кадр();
 default boolean перематываемый(){return false;}
 default void перемотать(long номер)throws IOException{throw new IOException("Перемотка недоступна");}
 @Override void close()throws IOException;
}
