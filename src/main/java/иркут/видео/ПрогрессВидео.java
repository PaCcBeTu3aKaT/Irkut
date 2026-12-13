package иркут.видео;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class ПрогрессВидео {
 private final long frames,us;private final СостояниеЭкспортаВидео state;private final String error;
 public ПрогрессВидео(long frames,long us,СостояниеЭкспортаВидео state,String error){if(frames<0||us<0)throw new IllegalArgumentException("Прогресс");this.frames=frames;this.us=us;this.state=java.util.Objects.requireNonNull(state);this.error=java.util.Objects.requireNonNull(error);}
 public long кадров(){return frames;} public long микросекунд(){return us;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public СостояниеЭкспортаВидео состояние(){return state;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public String ошибка(){return error;}
}
