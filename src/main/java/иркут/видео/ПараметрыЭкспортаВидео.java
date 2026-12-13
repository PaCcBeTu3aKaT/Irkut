package иркут.видео;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class ПараметрыЭкспортаВидео {
 private final long idle,total;private final РежимКодированияВидео mode;
 public ПараметрыЭкспортаВидео(РежимКодированияВидео mode,long idleMs,long totalMs){if(idleMs<100||idleMs>86400000L||totalMs<0)throw new IllegalArgumentException("Срок экспорта");this.mode=java.util.Objects.requireNonNull(mode);this.idle=idleMs;this.total=totalMs;}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ПараметрыЭкспортаВидео стандартные(РежимКодированияВидео mode){return new ПараметрыЭкспортаВидео(mode,60000,0);}
 public long бездействие_мс(){return idle;} public long общий_срок_мс(){return total;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public РежимКодированияВидео режим(){return mode;}
}
