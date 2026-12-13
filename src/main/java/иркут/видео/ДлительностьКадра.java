package иркут.видео;
import иркут.рантайм.IrkutMetadata;

@IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,module="иркут.видео")
public final class ДлительностьКадра {
 private final МеткаВремени value; private final boolean known;
 public ДлительностьКадра(МеткаВремени value){if(value.тики()<=0)throw new IllegalArgumentException("Длительность");this.value=value;known=true;}
 private ДлительностьКадра(){value=null;known=false;}
 @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public static ДлительностьКадра неизвестная(){return new ДлительностьКадра();}
 public boolean известна(){return known;} @IrkutMetadata(compilerVersion=IrkutMetadata.CURRENT_COMPILER_VERSION,nullability="return=nonnull") public МеткаВремени метка(){if(!known)throw new IllegalStateException("Длительность неизвестна");return value;}
 public double секунды(){return метка().секунды();}
}
