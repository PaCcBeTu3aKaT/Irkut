package иркут.видео;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public interface МедиаЗвук extends AutoCloseable {
 default void проверить()throws java.io.IOException{}
 int частота(); long воспроизведено(); boolean конец();
 void запустить()throws java.io.IOException; void пауза()throws java.io.IOException; void перемотать(double секунды)throws java.io.IOException;
 @Override void close()throws java.io.IOException;
}
