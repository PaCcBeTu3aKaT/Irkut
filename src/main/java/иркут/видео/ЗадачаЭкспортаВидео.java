package иркут.видео;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public interface ЗадачаЭкспортаВидео extends AutoCloseable { @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") ПрогрессВидео прогресс(); void отменить(); boolean ожидать(long ms)throws InterruptedException; @Override void close(); }
